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
def cs = namespace("lib/cloudstats")

// Pull vars from binding into script for type safety / code assistance
CloudStatistics stats = my

def index = stats.index
def activities = stats.activities

l.'settings-subpage'(permission: stats.getRequiredPermission(), width: "wide") {
    cs.summary(activities: activities, health: new Health(activities))

    if (!index.healthByCloud().isEmpty()) {
        section(class: "jenkins-section") {
            h2(class: "jenkins-section__title", "Clouds")
            div(class: "jenkins-item-list") {
                index.healthByCloud().each { String cloud, Health ch ->
                    // the cloud's own statistics, while it exists
                    def c = app.getCloud(cloud)
                    cs.health(name: cloud, health: ch, href: c == null ? null : "${rootURL}/manage/${c.url}cloud-stats/")
                }
            }
        }
    }

    section(class: "jenkins-section", id: "cloud-stats-attempts") {
        h2(class: "jenkins-section__title", "Provisioning attempts")
        cs.attempts(stats: stats, activities: activities)
    }
}
