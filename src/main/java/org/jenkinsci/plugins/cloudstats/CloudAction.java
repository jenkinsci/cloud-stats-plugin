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

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Computer;
import hudson.slaves.Cloud;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import jenkins.model.Jenkins;
import jenkins.model.Tab;
import jenkins.model.TransientActionFactory;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.Stapler;
import org.kohsuke.stapler.StaplerRequest2;

/**
 * The statistics of a cloud: a tab of its page, and a summary on its overview.
 *
 * @author ogondza.
 */
@Restricted(NoExternalUse.class)
public class CloudAction extends Tab {

    public final Cloud cloud;

    public CloudAction(Cloud cloud) {
        super(cloud);
        this.cloud = cloud;
    }

    public CloudStatistics getCloudStatistics() {
        return CloudStatistics.get();
    }

    /**
     * An activity of this cloud, so that its pages are among the cloud's.
     *
     * @param hashString The fingerprint of the activity's ID.
     */
    @Restricted(NoExternalUse.class) // Stapler only
    public @CheckForNull ProvisioningActivity getActivity(@NonNull String hashString) {
        CloudStatistics stats = getCloudStatistics();
        Jenkins.get().checkPermission(stats.getRequiredPermission());
        ProvisioningActivity activity = stats.getActivity(hashString);
        return activity != null && activity.getId().getCloudName().equals(cloud.name) ? activity : null;
    }

    /** The URL of this tab, below the root, for links to the cloud's attempts. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull String getBase() {
        return "manage/" + cloud.getUrl() + getUrlName() + "/";
    }

    /** All the cloud's attempts. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull ActivityList getActivities() {
        return new ActivityList(getCloudStatistics().getIndex().forCloud(cloud.name));
    }

    @Restricted(NoExternalUse.class) // view only
    public @NonNull Health getHealth() {
        return getCloudStatistics().getIndex().cloudHealth(cloud.name);
    }

    /** The agents of this cloud. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull List<Computer> getComputers() {
        List<Computer> computers = new ArrayList<>();
        for (Computer c : Jenkins.get().getComputers()) {
            if (c instanceof TrackedItem item
                    && item.getId() != null
                    && item.getId().getCloudName().equals(cloud.name)) {
                computers.add(c);
            }
        }
        return computers;
    }

    /** What the tab shows: the statistics of the cloud, or of the template in {@code ?template=}. */
    @Restricted(NoExternalUse.class) // view only
    public @NonNull View getView() {
        StaplerRequest2 request = Stapler.getCurrentRequest2();
        return new View(request == null ? null : request.getParameter("template"));
    }

    /** The statistics of the cloud, or of one of its templates. */
    @Restricted(NoExternalUse.class) // view only
    public final class View {
        private final ActivityIndex index = getCloudStatistics().getIndex();
        private final @CheckForNull Map<String, Health> templates =
                index.healthByTemplate().get(cloud.name);
        /** The template shown, or null for the whole cloud. */
        private final @CheckForNull String template;

        private View(@CheckForNull String template) {
            // only a template that the cloud has attempts of
            this.template = template != null && templates != null && templates.containsKey(template) ? template : null;
        }

        public @CheckForNull String getTemplate() {
            return template;
        }

        public @NonNull String getTitle() {
            return template == null ? getDisplayName() : getDisplayName() + " of " + template;
        }

        public @NonNull ActivityList getActivities() {
            return new ActivityList(
                    template == null ? index.forCloud(cloud.name) : index.forTemplate(cloud.name, template));
        }

        public @NonNull Health getHealth() {
            return template == null ? index.cloudHealth(cloud.name) : index.templateHealth(cloud.name, template);
        }

        /** The part of the query that the summary's links keep, ending in {@code &}. */
        public @NonNull String getQuery() {
            return template == null ? "" : HealthRow.templateQuery(template) + "&";
        }

        /**
         * The templates, the least healthy first; each opens its own statistics, the one shown the cloud's.
         *
         * @return empty when the cloud reports no templates.
         */
        public @NonNull List<HealthRow> getTemplates() {
            List<HealthRow> rows = new ArrayList<>();
            if (templates == null || templates.keySet().equals(Collections.singleton(null))) {
                return rows;
            }
            List<Map.Entry<String, Health>> entries = new ArrayList<>(templates.entrySet());
            entries.sort(Map.Entry.comparingByValue((a, b) -> a.getCurrent().compareTo(b.getCurrent())));
            for (Map.Entry<String, Health> e : entries) {
                String t = e.getKey();
                boolean selected = t == null ? template == null : t.equals(template);
                rows.add(new HealthRow(t, e.getValue(), selected ? "." : "?" + HealthRow.templateQuery(t), selected));
            }
            return rows;
        }
    }

    @CheckForNull
    @Override
    public String getIconFileName() {
        return "symbol-analytics";
    }

    @NonNull
    @Override
    public String getDisplayName() {
        return "Statistics";
    }

    @CheckForNull
    @Override
    public String getUrlName() {
        return "cloud-stats";
    }

    @Extension
    public static final class CloudActionFactory extends TransientActionFactory<Cloud> {
        @Override
        public Class<Cloud> type() {
            return Cloud.class;
        }

        @NonNull
        @Override
        public Collection<? extends Tab> createFor(@NonNull Cloud cloud) {
            return Collections.singletonList(new CloudAction(cloud));
        }
    }
}
