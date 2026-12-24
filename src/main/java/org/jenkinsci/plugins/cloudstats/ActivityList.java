/*
 * The MIT License
 *
 * Copyright (c) Red Hat, Inc.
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

import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * Provisioning attempts as the views list and count them.
 */
@Restricted(NoExternalUse.class) // view only
public final class ActivityList {

    private static final Comparator<ProvisioningActivity> NEWEST_FIRST =
            Comparator.comparingLong(ProvisioningActivity::getStartedTimestamp).reversed();

    private final @NonNull List<ProvisioningActivity> activities;

    public ActivityList(@NonNull Collection<ProvisioningActivity> activities) {
        this.activities = new ArrayList<>(activities);
    }

    /** The attempts, the most recent first. */
    public @NonNull List<ProvisioningActivity> getNewestFirst() {
        List<ProvisioningActivity> sorted = new ArrayList<>(activities);
        sorted.sort(NEWEST_FIRST);
        return sorted;
    }

    /** The most recent attempts that had a problem, at most {@code max} of them. */
    public @NonNull ActivityList newestProblems(int max) {
        return new ActivityList(getNewestFirst().stream()
                .filter(a -> a.getStatus() != ProvisioningActivity.Status.OK)
                .limit(max)
                .toList());
    }

    /** The filter tabs: all the attempts, and those that failed, had warnings or are in progress. */
    public @NonNull List<Filter> getFilters() {
        return List.of(
                new Filter("all", "All", getTotal()),
                new Filter("failed", "Failed", count("failed")),
                new Filter("warning", "Warnings", count("warning")),
                new Filter("running", "In progress", count("running")));
    }

    /** A filter tab: what it matches, its label and how many attempts it matches. */
    public static final class Filter {
        private final String name;
        private final String label;
        private final int count;

        private Filter(String name, String label, int count) {
            this.name = name;
            this.label = label;
            this.count = count;
        }

        public String getName() {
            return name;
        }

        public String getLabel() {
            return label;
        }

        public int getCount() {
            return count;
        }

        /** All is selected until the script applies the filter in the query. */
        public boolean isAll() {
            return "all".equals(name);
        }
    }

    public int getTotal() {
        return activities.size();
    }

    public boolean isEmpty() {
        return activities.isEmpty();
    }

    /** How many attempts a filter tab matches: failed, warning, running or succeeded. */
    public int count(@NonNull String kind) {
        return (int) activities.stream().filter(a -> a.getKind().equals(kind)).count();
    }

    public int getFailed() {
        return (int) activities.stream()
                .filter(a -> a.getStatus() == ProvisioningActivity.Status.FAIL)
                .count();
    }

    /** Provisioning or launching. */
    public int getInProgress() {
        return countIn(ProvisioningActivity.Phase.PROVISIONING) + countIn(ProvisioningActivity.Phase.LAUNCHING);
    }

    public int getOperating() {
        return countIn(ProvisioningActivity.Phase.OPERATING);
    }

    private int countIn(@NonNull ProvisioningActivity.Phase phase) {
        return (int)
                activities.stream().filter(a -> a.getCurrentPhase() == phase).count();
    }
}
