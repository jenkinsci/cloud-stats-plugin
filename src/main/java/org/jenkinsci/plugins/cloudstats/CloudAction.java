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
import hudson.slaves.Cloud;
import java.util.Collection;
import java.util.Collections;
import jenkins.model.Jenkins;
import jenkins.model.Tab;
import jenkins.model.TransientActionFactory;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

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

    @CheckForNull
    @Override
    public String getIconFileName() {
        return "symbol-analytics";
    }

    @CheckForNull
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
