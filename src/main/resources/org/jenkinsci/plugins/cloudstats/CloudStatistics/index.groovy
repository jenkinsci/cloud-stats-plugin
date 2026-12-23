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

package org.jenkinsci.plugins.cloudstats.CloudStatistics

import org.jenkinsci.plugins.cloudstats.CloudStatistics
import org.jenkinsci.plugins.cloudstats.Health

def l = namespace(lib.LayoutTagLib)
def f = namespace(lib.FormTagLib)
def cs = namespace("lib/cloudstats")
def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
CloudStatistics stats = my

def score = { Health.Report report ->
    l.icon("class": "${report.weather.iconClassName} icon-sm", alt: report.weather.score + "")
    st.nbsp()
    text(report)
}

// wide: the attempts have eight columns
l.'settings-subpage'(permission: stats.getRequiredPermission(), width: "wide") {
    table(class: "sortable jenkins-table", id: "cloud-stats-overview") {
        thead {
            tr {
                th("Cloud"); th("Template"); th("Overall success rate"); th("Current success rate");
                th("Sample count")
            }
        }
        tbody {
            def index = stats.index
            def templateHealth = index.healthByTemplate()
            index.healthByCloud().each { String cloud, Health ch ->
                tr {
                    td {
                        // the cloud's own statistics, while it exists
                        def c = app.getCloud(cloud)
                        if (c == null) {
                            text(cloud)
                        } else {
                            a(href: "${rootURL}/${c.url}cloud-stats/", cloud)
                        }
                    }
                    td()
                    td { score(ch.overall) }
                    td { score(ch.current) }
                    td(ch.numSamples)
                }
                def templates = templateHealth.get(cloud)
                if (templates.size() != 1 || templates.get(null) == null) {
                    templates.each { String template, Health th ->
                        tr {
                            td()
                            td(template)
                            td { score(th.overall) }
                            td { score(th.current) }
                            td(th.numSamples)
                        }
                    }
                }
            }
        }
    }

    f.section(title: 'Provisioning attempts') {
        cs.attempts(stats: stats, activities: stats.activities)
    }
}
