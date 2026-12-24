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
import java.io.FileNotFoundException;
import java.io.Serializable;
import java.nio.file.NoSuchFileException;
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity.Status;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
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

    /** The colour of the attachment's title: of an error, a warning or neither. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getColorClass() {
        return switch (status) {
            case FAIL -> "jenkins-!-error-color";
            case WARN -> "jenkins-!-warning-color";
            case OK -> "jenkins-!-text-color-secondary";
        };
    }

    /** Whether it holds a stack trace, which the attempt's page shows inline. */
    @Restricted(NoExternalUse.class) // view only
    public boolean isException() {
        return this instanceof ExceptionAttachment;
    }

    /** The cloud's tab the page is among, when it was reached from there. */
    @Restricted(NoExternalUse.class) // view only
    public @CheckForNull CloudAction getCloudAction() {
        return ProvisioningActivity.findCloudAction();
    }

    @Restricted(NoExternalUse.class) // view only
    public @NonNull CloudStatistics getCloudStatistics() {
        return CloudStatistics.get();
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
}
