/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2016 Red Hat, Inc.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package org.jenkinsci.plugins.cloudstats;

import com.google.common.annotations.VisibleForTesting;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Functions;
import hudson.model.Action;
import hudson.model.TaskListener;
import hudson.util.StreamTaskListener;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity.Status;
import org.kohsuke.stapler.export.Exported;
import org.kohsuke.stapler.export.ExportedBean;

/** Additional information attached to the {@link PhaseExecution}. */
@ExportedBean
public class PhaseExecutionAttachment implements Action, Serializable {

    private final @NonNull ProvisioningActivity.Status status;
    private final @NonNull String title;

    public PhaseExecutionAttachment(@NonNull ProvisioningActivity.Status status, @NonNull String title) {
        this.status = status;
        this.title = title;
    }

    /**
     * Status the execution entered once this got attached.
     *
     * @return {@link Status#OK} in case of informative attachment, {@link Status#WARN} in case
     *     provisioning continued, but there is something worth attention on this attachment anyway
     *     or {@link Status#FAIL} in case provisioning failed with this attachment explaining the
     *     cause.
     */
    @Exported
    public @NonNull ProvisioningActivity.Status getStatus() {
        return status;
    }

    /** Single line description of the attachment nature. */
    @Exported
    public @NonNull String getTitle() {
        return title.replace('\n', ' ');
    }

    @Override
    public String getIconFileName() {
        return null;
    }

    @Override
    public @NonNull String getDisplayName() {
        String title = getTitle();
        return title.length() < 50 ? title : title.substring(0, 49) + "…";
    }

    /**
     * Url fragment (without slashes) to provide URL subspace for this attachment.
     *
     * @return non-null, in case the attachment serves some more content. null otherwise.
     */
    @Override
    public @CheckForNull String getUrlName() {
        return null;
    }

    @ExportedBean
    public static final class ExceptionAttachment extends PhaseExecutionAttachment {

        public static final long serialVersionUID = 0;

        // Replaced by text field
        @Deprecated
        private transient Throwable throwable;

        private /*final*/ @NonNull String text;

        @SuppressFBWarnings("RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE")
        private Object readResolve() {
            if (text != null) {
                return this;
            }

            // Failed to deserialize
            if (throwable == null) {
                text = "Plugin was unable to deserialize the exception from version 0.12 or older";
            } else {
                text = Functions.printThrowable(throwable);
                throwable = null;
            }
            return this;
        }

        public ExceptionAttachment(@NonNull ProvisioningActivity.Status status, @NonNull Throwable throwable) {
            super(status, extractTitle(throwable));
            this.text = Functions.printThrowable(throwable);
        }

        /** Extract meaningful message from an exception */
        @VisibleForTesting /*package*/
        static String extractTitle(@NonNull Throwable throwable) {
            String message = throwable.getMessage();

            // The message might be empty (NPE for example) so get the type at least
            if (message == null) {
                return throwable.getClass().getSimpleName();
            }

            // "NoSuchFileException: /foo/bar"
            if (throwable instanceof NoSuchFileException || throwable instanceof FileNotFoundException) {
                return throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
            }

            return message;
        }

        public ExceptionAttachment(
                @NonNull ProvisioningActivity.Status status, @NonNull String title, @NonNull Throwable throwable) {
            super(status, title);
            this.text = Functions.printThrowable(throwable);
        }

        /**
         * @deprecated Use #getText() instead.
         */
        @Deprecated
        public Throwable getCause() {
            return throwable;
        }

        /**
         * Full stack trace of the exception.
         *
         * <p>Exported over the remote API at the same {@link hudson.security.Permission} level as
         * the Cloud Statistics management page ({@link jenkins.model.Jenkins#SYSTEM_READ}), which
         * already renders this information as HTML. No additional redaction is applied here because
         * any caller who can reach {@code /manage/cloud-stats/api/} can equally reach the
         * attachment's own HTML page at the same permission level.
         */
        @Exported
        public @NonNull String getText() {
            return text;
        }

        @Override
        public String toString() {
            return "Exception attachment: " + getTitle();
        }

        @Override
        public @NonNull String getUrlName() {
            return "exception";
        }
    }

    /**
     * Free-form log of what a cloud plugin did during a phase, for example the steps of preparing
     * and launching an agent.
     *
     * <p>Attach it with {@link CloudStatistics#attach} and write to {@link #getListener()}. Only
     * the last 64K characters (see {@link #MAX_CHARS_PROPERTY}) are kept so the stored statistics
     * stay small. The text is saved with the next save of the statistics, which happens on every phase change.
     *
     * @since TODO
     */
    @ExportedBean
    public static final class LogAttachment extends PhaseExecutionAttachment {

        private static final long serialVersionUID = 1L;

        /** System property holding the number of trailing characters kept per log. */
        static final String MAX_CHARS_PROPERTY = LogAttachment.class.getName() + ".maxChars";

        static int maxChars() {
            return Math.max(Integer.getInteger(MAX_CHARS_PROPERTY, 64 * 1024), 0);
        }

        private volatile @NonNull String text = "";
        private volatile boolean truncated;

        @SuppressFBWarnings(value = "SE_TRANSIENT_FIELD_NOT_RESTORED", justification = "created lazily in getListener()")
        private transient TaskListener listener;

        public LogAttachment(@NonNull String title) {
            this(ProvisioningActivity.Status.OK, title);
        }

        public LogAttachment(@NonNull ProvisioningActivity.Status status, @NonNull String title) {
            super(status, title);
        }

        /** Listener whose output ends up in this attachment. */
        public synchronized @NonNull TaskListener getListener() {
            if (listener == null) {
                listener = new StreamTaskListener(new LineOutputStream(), StandardCharsets.UTF_8);
            }
            return listener;
        }

        /** Append text directly, for callers that don't need a {@link TaskListener}. */
        public synchronized void append(@NonNull String chunk) {
            String combined = text + chunk;
            int max = maxChars();
            if (combined.length() > max) {
                combined = combined.substring(combined.length() - max);
                truncated = true;
            }
            text = combined;
        }

        /** Logged text, prefixed with a note when earlier output was dropped. */
        @Exported
        public @NonNull String getText() {
            return truncated ? "[earlier output was dropped]\n" + text : text;
        }

        @Override
        public String toString() {
            return "Log attachment: " + getTitle();
        }

        @Override
        public @NonNull String getUrlName() {
            return "log";
        }

        /** Collects bytes until a line ends, so multi-byte characters are never split. */
        private final class LineOutputStream extends OutputStream {
            private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                pending.write(b);
                if (b == '\n') {
                    flush();
                }
            }

            @Override
            public synchronized void flush() {
                if (pending.size() > 0) {
                    append(pending.toString(StandardCharsets.UTF_8));
                    pending.reset();
                }
            }

            @Override
            public void close() {
                flush();
            }
        }
    }
}
