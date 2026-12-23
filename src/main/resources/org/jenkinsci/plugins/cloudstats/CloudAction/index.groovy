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

import java.nio.charset.StandardCharsets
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
Map<String, Health> templates = index.healthByTemplate().get(cloudName)
// ?template=: only that template's statistics, chosen from the list of templates
String template = request.getParameter("template")
if (template != null && (templates == null || !templates.containsKey(template))) {
    template = null
}
def activities = template == null ? index.forCloud(cloudName) : index.forTemplate(cloudName, template)
Health health = template == null ? index.cloudHealth(cloudName) : index.templateHealth(cloudName, template)
def templateQuery = { String t -> "template=" + URLEncoder.encode(t, StandardCharsets.UTF_8) }

// no title: the tab, a URL of its own, is in the breadcrumbs already
l.'cloud-subpage'(cloud: action.cloud) {
    l.'app-bar'(title: template == null ? action.displayName : "${action.displayName} of ${template}",
            headingLevel: "h2") {
        if (template != null) {
            a(class: "jenkins-button", href: ".") {
                l.icon(src: "symbol-close")
                text("All templates")
            }
        }
    }

    cs.summary(activities: activities, health: health, query: template == null ? "" : templateQuery(template) + "&")

    // the templates, unless the cloud reports none; each shows only its own statistics
    if (templates != null && templates.keySet() != [null] as Set) {
        section(class: "jenkins-section") {
            h2(class: "jenkins-section__title", "Templates")
            div(class: "jenkins-item-list") {
                templates.sort { a, b -> a.value.current <=> b.value.current }.each { String t, Health th ->
                    boolean selected = t == template
                    cs.health(name: t, health: th, selected: selected, href: selected ? "." : "?" + templateQuery(t))
                }
            }
        }
    }

    section(class: "jenkins-section", id: "cloud-stats-attempts") {
        h2(class: "jenkins-section__title", "Provisioning attempts")
        cs.attempts(stats: action.cloudStatistics, activities: activities, base: base, showCloud: false)
    }
}
