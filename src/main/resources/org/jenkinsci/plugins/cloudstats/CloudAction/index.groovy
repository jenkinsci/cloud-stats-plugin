/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2026 the Jenkins project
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

package org.jenkinsci.plugins.cloudstats.CloudAction

import org.jenkinsci.plugins.cloudstats.ActivityIndex
import org.jenkinsci.plugins.cloudstats.CloudAction
import org.jenkinsci.plugins.cloudstats.Health

def l = namespace(lib.LayoutTagLib)
def f = namespace(lib.FormTagLib)
def cs = namespace("lib/cloudstats")
def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
CloudAction action = my

String cloudName = action.cloud.name
ActivityIndex index = action.cloudStatistics.index

def score = { Health.Report report ->
    l.icon("class": "${report.weather.iconClassName} icon-sm", alt: report.weather.score + "")
    st.nbsp()
    text(report)
}

// no title: the tab, a URL of its own, is in the breadcrumbs already
l.'cloud-subpage'(cloud: action.cloud) {
    l.'app-bar'(title: action.displayName, headingLevel: "h2")

    Health cloudHealth = index.cloudHealth(cloudName)
    table(class: "sortable jenkins-table", id: "cloud-stats-overview") {
        thead {
            tr {
                th("Template"); th("Overall success rate"); th("Current success rate"); th("Sample count")
            }
        }
        tbody {
            tr {
                td { b("All templates") }
                td { score(cloudHealth.overall) }
                td { score(cloudHealth.current) }
                td(cloudHealth.numSamples)
            }
            Map<String, Health> templates = index.healthByTemplate().get(cloudName)
            if (templates != null && (templates.size() != 1 || templates.get(null) == null)) {
                templates.each { String template, Health th ->
                    tr {
                        td(template)
                        td { score(th.overall) }
                        td { score(th.current) }
                        td(th.numSamples)
                    }
                }
            }
        }
    }

    f.section(title: "Provisioning attempts") {
        cs.attempts(stats: action.cloudStatistics, activities: index.forCloud(cloudName), showCloud: false)
    }
}
