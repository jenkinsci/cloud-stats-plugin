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
def cs = namespace("lib/cloudstats")

// Pull vars from binding into script for type safety / code assistance
CloudAction action = my

String cloudName = action.cloud.name
ActivityIndex index = action.cloudStatistics.index
String base = "manage/${action.cloud.url}${action.urlName}/"
def activities = index.forCloud(cloudName)

// no title: the tab, a URL of its own, is in the breadcrumbs already
l.'cloud-subpage'(cloud: action.cloud) {
    l.'app-bar'(title: action.displayName, headingLevel: "h2")

    cs.summary(activities: activities, health: index.cloudHealth(cloudName))

    // the templates, unless the cloud reports none
    Map<String, Health> templates = index.healthByTemplate().get(cloudName)
    if (templates != null && templates.keySet() != [null] as Set) {
        section(class: "jenkins-section") {
            h2(class: "jenkins-section__title", "Templates")
            div(class: "jenkins-item-list") {
                templates.sort { a, b -> a.value.current <=> b.value.current }.each { String template, Health th ->
                    cs.health(name: template, health: th)
                }
            }
        }
    }

    section(class: "jenkins-section", id: "cloud-stats-attempts") {
        h2(class: "jenkins-section__title", "Provisioning attempts")
        cs.attempts(stats: action.cloudStatistics, activities: activities, base: base, showCloud: false)
    }
}
