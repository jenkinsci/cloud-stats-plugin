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
import hudson.Extension;
import hudson.widgets.Widget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import jenkins.model.Jenkins;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.DoNotUse;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * @author ogondza.
 */
@Restricted(DoNotUse.class)
@Extension(ordinal = 300) // Above queue
public class StatsWidget extends Widget {

    public boolean isDisplayed() {
        Jenkins instance = Jenkins.get();
        return !instance.clouds.isEmpty()
                && instance.hasPermission(CloudStatistics.get().getRequiredPermission());
    }

    /** Each cloud's row, followed by those of its templates. */
    @Restricted(NoExternalUse.class) // view only
    public List<Row> getRows() {
        ActivityIndex index = CloudStatistics.get().getIndex();
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<String, Map<String, Health>> e : index.healthByTemplate().entrySet()) {
            String cloudName = e.getKey();
            rows.add(
                    new Row(cloudName, index.cloudHealth(cloudName).getCurrent(), CloudAction.urlOf(cloudName), false));
            Map<String, Health> templates = e.getValue();
            // If the only template is the fake one there is no reason to report it as it represents the cloud
            if (!templates.keySet().equals(Collections.singleton(null))) {
                for (Map.Entry<String, Health> t : templates.entrySet()) {
                    String name = t.getKey() == null ? HealthRow.NO_TEMPLATE : t.getKey();
                    rows.add(new Row(name, t.getValue().getCurrent(), null, true));
                }
            }
        }
        return rows;
    }

    /** A cloud or a template, with its current health. */
    @Restricted(NoExternalUse.class) // view only
    public static final class Row {
        private final String name;
        private final Health.Report score;
        private final @CheckForNull String url;
        private final boolean template;

        private Row(String name, Health.Report score, @CheckForNull String url, boolean template) {
            this.name = name;
            this.score = score;
            this.url = url;
            this.template = template;
        }

        public String getName() {
            return name;
        }

        public Health.Report getScore() {
            return score;
        }

        /** The cloud's statistics, below the root, or null when the name links nowhere. */
        public @CheckForNull String getUrl() {
            return url;
        }

        public boolean isTemplate() {
            return template;
        }
    }
}
