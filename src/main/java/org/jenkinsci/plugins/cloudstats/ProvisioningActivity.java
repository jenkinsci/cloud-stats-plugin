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

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import edu.umd.cs.findbugs.annotations.Nullable;
import hudson.Util;
import hudson.model.ModelObject;
import hudson.slaves.Cloud;
import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import jenkins.model.Jenkins;
import net.jcip.annotations.GuardedBy;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.Ancestor;
import org.kohsuke.stapler.Stapler;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.export.Exported;
import org.kohsuke.stapler.export.ExportedBean;

/**
 * Record of provisioning attempt lifecycle.
 *
 * @author ogondza.
 */
@ExportedBean
public final class ProvisioningActivity implements ModelObject, Comparable<ProvisioningActivity> {

    public static final String PREMATURE_COMPLETION_DETECTED =
            "Provisioning activity was completed before reaching OPERATING phase without reporting a problem";

    /** Progress of an activity. */
    public enum Phase {
        /** Acquiring the agent is in progress. */
        PROVISIONING,
        /** Agent is being launched, */
        LAUNCHING,
        /** The node is connected as Jenkins agent, possibly running builds. */
        OPERATING,
        /**
         * The resources (if any) as well as the computer should be gone.
         *
         * <p>This phase is never terminated.
         */
        COMPLETED
    }

    public enum Status {
        /** All went well. */
        OK,
        /**
         * There was a problem worth looking at, though provisioning managed to proceed.
         *
         * <p>The identification of the cause should be in attachment.
         */
        WARN,
        /**
         * The activity was aborted because of a problem so it never delivered functional agent.
         *
         * <p>The identification of the cause should be in attachment.
         */
        FAIL
    }

    /**
     * Activity identifier.
     *
     * <p>Used to a) uniquely identify the activity throughout the lifecycle and b) map
     * Computer/Node/PlannedNode to its cloud/template.
     */
    @ExportedBean
    public static final class Id implements Serializable {
        private final @NonNull String cloudName;
        private final @CheckForNull String templateName;
        private final @CheckForNull String nodeName;

        /** Unique identifier of the activity. */
        private final int fingerprint;

        /**
         * @param cloudName Name of the cloud that initiated this activity.
         * @param templateName Name of the template that initiated this activity.
         * @param nodeName Name of the agent to be provisioned. Of the name of the agent is not
         *     known ahead, it can be <code>null</code> cloud stats plugin will update it once it
         *     will be known.
         */
        public Id(@NonNull String cloudName, @CheckForNull String templateName, @CheckForNull String nodeName) {
            this.cloudName = cloudName;
            this.templateName = templateName;
            this.nodeName = nodeName;
            this.fingerprint = System.identityHashCode(this) ^ (int) System.currentTimeMillis();
        }

        public Id(@NonNull String cloudName, @CheckForNull String templateName) {
            this(cloudName, templateName, null);
        }

        public Id(@NonNull String cloudName) {
            this(cloudName, null);
        }

        /**
         * Clone the Id with different name set.
         *
         * <p>The created Id is equal to this one.
         */
        public @NonNull Id named(@NonNull String name) {
            return new Id(this, name);
        }

        private Id(@NonNull Id id, @NonNull String name) {
            cloudName = id.cloudName;
            templateName = id.templateName;
            fingerprint = id.fingerprint;
            nodeName = name;
        }

        /** Name of the cloud that initiated this activity. */
        @Exported
        public @NonNull String getCloudName() {
            return cloudName;
        }

        /**
         * Name of the template used to provision this agent. <code>null</code> if no further
         * distinction is needed except for cloud name.
         */
        @Exported
        public @CheckForNull String getTemplateName() {
            return templateName;
        }

        /**
         * Name of the agent to be provisioned by this activity. <code>null</code> if not known
         * ahead.
         */
        @Exported
        public @CheckForNull String getNodeName() {
            return nodeName;
        }

        /** Unique fingerprint of this activity. */
        @Exported
        public int getFingerprint() {
            return fingerprint;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            Id id = (Id) o;
            return fingerprint == id.fingerprint;
        }

        @Override
        public int hashCode() {
            return Objects.hash(fingerprint);
        }

        @Override
        public String toString() {
            return "ProvisioningActivity for %s/%s/%s (%d)".formatted(cloudName, templateName, nodeName, fingerprint);
        }
    }

    private final @NonNull Id id;

    @GuardedBy("id")
    private @Nullable String name;

    /** All phases the activity has started so far. */
    private final Map<Phase, PhaseExecution> progress;

    {
        progress = Collections.synchronizedMap(new LinkedHashMap<>(Phase.values().length));
        progress.put(Phase.PROVISIONING, null);
        progress.put(Phase.LAUNCHING, null);
        progress.put(Phase.OPERATING, null);
        progress.put(Phase.COMPLETED, null);
    }

    public ProvisioningActivity(@NonNull Id id) {
        this.id = id;
        enter(new PhaseExecution(Phase.PROVISIONING));

        // No need to synchronize since in constructor
        String name = id.nodeName;
        if (name == null) {
            name = id.templateName;
        }
        if (name == null) {
            name = id.cloudName;
        }
        this.name = name;
    }

    /*package for testing*/ ProvisioningActivity(@NonNull Id id, long started) {
        this.id = id;
        enter(new PhaseExecution(Phase.PROVISIONING, started));

        // No need to synchronize since in constructor
        String name = id.nodeName;
        if (name == null) {
            name = id.templateName;
        }
        if (name == null) {
            name = id.cloudName;
        }
        this.name = name;
    }

    @Exported
    public @NonNull Id getId() {
        return id;
    }

    public @NonNull Date getStarted() {
        synchronized (progress) {
            return progress.get(Phase.PROVISIONING).getStarted();
        }
    }

    @Exported
    public long getStartedTimestamp() {
        synchronized (progress) {
            return progress.get(Phase.PROVISIONING).getStartedTimestamp();
        }
    }

    /** {@link PhaseExecution} or null in case it is/was not executed. */
    public @CheckForNull PhaseExecution getPhaseExecution(@NonNull Phase phase) {
        synchronized (progress) {
            return progress.get(phase);
        }
    }

    /**
     * Get a snapshot of phase executions for phases that have already started.
     *
     * <p>Phases that have not yet been entered are absent from the returned map. The iteration
     * order follows declaration order of {@link Phase}.
     *
     * @return Unmodifiable map of started {@link Phase}s to their (non-null) {@link PhaseExecution}.
     */
    @Exported(inline = true)
    public @NonNull Map<Phase, PhaseExecution> getPhaseExecutions() {
        synchronized (progress) {
            LinkedHashMap<Phase, PhaseExecution> snapshot = new LinkedHashMap<>(progress.size());
            for (Map.Entry<Phase, PhaseExecution> entry : progress.entrySet()) {
                if (entry.getValue() != null) {
                    snapshot.put(entry.getKey(), entry.getValue());
                }
            }
            return Collections.unmodifiableMap(snapshot);
        }
    }

    /** Get current {@link PhaseExecution}. */
    public @NonNull PhaseExecution getCurrentPhaseExecution() {
        synchronized (progress) {
            PhaseExecution ex = progress.get(Phase.COMPLETED);
            if (ex != null) {
                return ex;
            }

            ex = progress.get(Phase.OPERATING);
            if (ex != null) {
                return ex;
            }

            ex = progress.get(Phase.LAUNCHING);
            if (ex != null) {
                return ex;
            }

            ex = progress.get(Phase.PROVISIONING);
            if (ex != null) {
                return ex;
            }

            throw new IllegalStateException("Unknown provisioning state of " + getDisplayName());
        }
    }

    /** Get current {@link Phase}. */
    @Exported
    public @NonNull Phase getCurrentPhase() {
        return getCurrentPhaseExecution().getPhase();
    }

    /**
     * Status of the activity as a whole.
     *
     * <p>It is the works status of any of the phases, OK by default.
     */
    @Exported
    public @NonNull Status getStatus() {
        synchronized (progress) {
            Status status = Status.OK;
            for (PhaseExecution e : progress.values()) {
                if (e == null) {
                    continue;
                }
                Status s = e.getStatus();
                if (status.ordinal() < s.ordinal()) {
                    status = s;
                }
            }
            return status;
        }
    }

    /**
     * Make the phase of this activity entered.
     *
     * @throws IllegalArgumentException In case phases are entered repeatedly.
     */
    public void enter(@NonNull Phase phase) {
        synchronized (progress) {
            if (progress.get(phase) != null) {
                throw new IllegalStateException("The phase " + phase + " has already started");
            }

            final Phase currentPhase = getCurrentPhase();
            if (currentPhase.compareTo(phase) >= 0) {
                throw new IllegalStateException("The phase " + getCurrentPhase() + " has already started");
            }

            progress.put(phase, new PhaseExecution(phase));

            if (phase == Phase.COMPLETED && currentPhase != Phase.OPERATING && getStatus() == Status.OK) {
                PhaseExecutionAttachment attachment =
                        new PhaseExecutionAttachment(Status.WARN, PREMATURE_COMPLETION_DETECTED);
                progress.get(Phase.COMPLETED).attach(attachment);
            }
        }
    }

    /*package for testing*/ void enter(@NonNull PhaseExecution pe) {
        synchronized (progress) {
            progress.put(pe.getPhase(), pe);
        }
    }

    /**
     * Make sure the phase of this activity is entered.
     *
     * <p>Exposed for convenience of clients that can be invoked repeatedly and have no easier way
     * to tell if phase was entered already, such as launch listener.
     *
     * @return {@code true} is phase was entered.
     */
    public boolean enterIfNotAlready(@NonNull Phase phase) {
        synchronized (progress) {
            // Entered or skipped
            if (progress.get(phase) != null || getCurrentPhase().compareTo(phase) >= 0) {
                return false;
            }
            progress.put(phase, new PhaseExecution(phase));
        }
        return true;
    }

    /**
     * Only to be invoked from {@link CloudStatistics#attach(ProvisioningActivity,
     * ProvisioningActivity.Phase, PhaseExecutionAttachment)}.
     */
    @Restricted(NoExternalUse.class)
    /*package*/ void attach(Phase phase, PhaseExecutionAttachment attachment) {
        PhaseExecution execution = getPhaseExecution(phase);
        if (execution == null) {
            throw new IllegalArgumentException("Phase " + phase + " not entered yet");
        }
        execution.attach(attachment);
    }

    @Exported
    public @CheckForNull String getName() {
        synchronized (id) {
            return name;
        }
    }

    @Override
    public @NonNull String getDisplayName() {
        return "Activity " + getName();
    }

    /**
     * Attach the name once we know what it is.
     *
     * <p>Should never be invoked by other plugins as it is only needed when name of the node is
     * discovered for the first time and during rename.
     */
    @Restricted(NoExternalUse.class)
    /*package*/ void rename(@NonNull String newName) {
        if (Util.fixEmptyAndTrim(newName) == null) {
            throw new IllegalArgumentException("Unable to rename to empty string");
        }
        synchronized (id) {
            name = newName;
        }
    }

    @Restricted(NoExternalUse.class) // Stapler only
    public PhaseExecution getPhase(@NonNull String phaseName) {
        Phase phase = Phase.valueOf(phaseName);
        return getPhaseExecution(phase);
    }

    /**
     * Get duration of the activity phase.
     *
     * @return Positive integer in case the phase is completed, negative in case it is in progress
     */
    @Restricted(NoExternalUse.class) // Stapler only
    public long getDuration(@NonNull PhaseExecution execution) {
        Phase phase = execution.getPhase();
        if (phase == Phase.COMPLETED) {
            throw new IllegalArgumentException();
        }

        // Find any later nonnull execution
        PhaseExecution next = null;
        for (Phase p : Phase.values()) {
            if (p.ordinal() <= phase.ordinal()) {
                continue;
            }
            next = getPhaseExecution(p);
            if (next != null) {
                break;
            }
        }

        long started = execution.getStartedTimestamp();
        return next != null ? next.getStartedTimestamp() - started : -(System.currentTimeMillis() - started);
    }

    public boolean isFor(Id id) {
        return id.fingerprint == this.id.fingerprint;
    }

    @Override
    public int compareTo(@NonNull ProvisioningActivity o) {
        return Long.compare(o.getStartedTimestamp(), getStartedTimestamp());
    }

    @Override
    public String toString() {
        return id.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (o == null) {
            return false;
        }
        if (o == this) {
            return true;
        }
        if (!o.getClass().equals(getClass())) {
            return false;
        }
        ProvisioningActivity rhs = (ProvisioningActivity) o;
        return id.equals(rhs.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode() * 31;
    }

    // view only: what the pages show of an attempt

    /** What a filter tab matches: failed, warning, running or succeeded. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getKind() {
        Status status = getStatus();
        if (status == Status.FAIL) {
            return "failed";
        }
        if (status == Status.WARN) {
            return "warning";
        }
        return isInProgress() ? "running" : "succeeded";
    }

    /** Provisioning or launching, as the In progress card and filter count it, whatever the status. */
    @Restricted(NoExternalUse.class) // view only
    public boolean isInProgress() {
        Phase phase = getCurrentPhase();
        return phase == Phase.PROVISIONING || phase == Phase.LAUNCHING;
    }

    /** The filter tabs that show the attempt, separated by spaces: its kind, and running while in progress. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getFilters() {
        String kind = getKind();
        return isInProgress() && !"running".equals(kind) ? kind + " running" : kind;
    }

    /** Whether a filter tab shows the attempt: failed, warning or running. */
    @Restricted(NoExternalUse.class) // view only
    public boolean matches(@NonNull String filter) {
        return Arrays.asList(getFilters().split(" ")).contains(filter);
    }

    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getKindIcon() {
        return switch (getKind()) {
            case "failed" -> "symbol-status-red";
            case "warning" -> "symbol-status-yellow";
            case "running" -> "symbol-status-blue-anime";
            default -> "symbol-status-blue";
        };
    }

    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getKindDescription() {
        return switch (getKind()) {
            case "failed" -> "Failed";
            case "warning" -> isInProgress() ? "In progress with warnings" : "Succeeded with warnings";
            case "running" -> "In progress";
            default -> "Succeeded";
        };
    }

    /** The name of the node, or the ID while it has none. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getLabel() {
        String name = getName();
        return name != null ? name : id.toString();
    }

    /**
     * Where the attempt was: the template, after the cloud when the list mixes clouds.
     *
     * @return null when there is nothing to show.
     */
    @Restricted(NoExternalUse.class) // view only
    public @CheckForNull String where(boolean showCloud) {
        String where = showCloud ? id.getCloudName() : null;
        String template = id.getTemplateName();
        if (template != null) {
            where = where == null ? template : where + " / " + template;
        }
        return where;
    }

    /** The time the attempt started, for a tooltip. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getStartedTime() {
        return formatTime(getStarted());
    }

    /** How long ago the attempt started. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getStartedAgo() {
        return Util.getTimeSpanString(System.currentTimeMillis() - getStartedTimestamp());
    }

    /** How long each phase took, or has taken so far, except the completion, which takes no time. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull List<String> getPhaseDurations() {
        List<String> durations = new ArrayList<>();
        for (Phase phase : Phase.values()) {
            PhaseExecution execution = getPhaseExecution(phase);
            if (execution == null || phase == Phase.COMPLETED) {
                continue;
            }
            long duration = getDuration(execution);
            durations.add(phaseLabel(phase) + " " + Util.getTimeSpanString(Math.abs(duration))
                    + (duration < 0 ? " so far" : ""));
        }
        return durations;
    }

    /** The problems of every phase: the attachments that are not merely informative. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull List<PhaseExecutionAttachment> getProblems() {
        List<PhaseExecutionAttachment> problems = new ArrayList<>();
        for (PhaseExecution execution : getPhaseExecutions().values()) {
            if (execution == null) {
                continue;
            }
            for (PhaseExecutionAttachment attachment : execution.getAttachments()) {
                if (attachment.getStatus() != Status.OK) {
                    problems.add(attachment);
                }
            }
        }
        return problems;
    }

    /** The phases the attempt has entered, in order. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull List<PhaseExecution> getEnteredPhases() {
        List<PhaseExecution> executions = new ArrayList<>();
        for (Phase phase : Phase.values()) {
            PhaseExecution execution = getPhaseExecution(phase);
            if (execution != null) {
                executions.add(execution);
            }
        }
        return executions;
    }

    /** The phase's name as a label, such as Provisioning. */
    @Restricted(NoExternalUse.class) // view only
    public static @NonNull String phaseLabel(@NonNull Phase phase) {
        String name = phase.name().toLowerCase(Locale.ENGLISH);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /** The icon of a phase's status, animated while the phase lasts. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String phaseIcon(@NonNull PhaseExecution execution) {
        String color = switch (execution.getStatus()) {
            case OK -> "blue";
            case WARN -> "yellow";
            case FAIL -> "red";
        };
        return "symbol-status-" + color + (phaseDuration(execution) < 0 ? "-anime" : "");
    }

    /** When the phase started, or for the completion when it happened. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String phaseStarted(@NonNull PhaseExecution execution) {
        boolean completed = execution.getPhase() == Phase.COMPLETED;
        return (completed ? "At " : "Started ")
                + Util.getTimeSpanString(System.currentTimeMillis() - execution.getStartedTimestamp()) + " ago";
    }

    /**
     * How long the phase took, or has run so far.
     *
     * @return null for the completion, which takes no time.
     */
    @Restricted(NoExternalUse.class) // view only
    public @CheckForNull String phaseDurationText(@NonNull PhaseExecution execution) {
        if (execution.getPhase() == Phase.COMPLETED) {
            return null;
        }
        long duration = phaseDuration(execution);
        return (duration < 0 ? "Running for " : "Took ") + Util.getTimeSpanString(Math.abs(duration));
    }

    private long phaseDuration(@NonNull PhaseExecution execution) {
        return execution.getPhase() == Phase.COMPLETED ? 0 : getDuration(execution);
    }

    /**
     * The statistics page of the attempt's cloud.
     *
     * @return null when the cloud no longer exists.
     */
    @Restricted(NoExternalUse.class) // view only
    public @CheckForNull String getCloudStatisticsUrl() {
        Cloud cloud = Jenkins.get().getCloud(id.getCloudName());
        return cloud == null ? null : "manage/" + cloud.getUrl() + "cloud-stats/";
    }

    /** The URL this attempt is shown at: among the cloud's pages, or under Manage Jenkins. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getRequestUrl() {
        StaplerRequest2 request = Stapler.getCurrentRequest2();
        Ancestor ancestor = request == null ? null : request.findAncestor(this);
        return ancestor == null ? "" : ancestor.getUrl();
    }

    /** The cloud's tab the page is among, when it was reached from there. */
    @Restricted(NoExternalUse.class) // view only
    public @CheckForNull CloudAction getCloudAction() {
        return findCloudAction();
    }

    @Restricted(NoExternalUse.class) // view only
    public @NonNull CloudStatistics getCloudStatistics() {
        return CloudStatistics.get();
    }

    /*package*/ static @CheckForNull CloudAction findCloudAction() {
        StaplerRequest2 request = Stapler.getCurrentRequest2();
        return request == null ? null : request.findAncestorObject(CloudAction.class);
    }

    /*package*/ static @NonNull String formatTime(@NonNull Date date) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }
}
