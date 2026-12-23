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

package org.jenkinsci.plugins.cloudstats.ProvisioningActivity

import org.jenkinsci.plugins.cloudstats.CloudAction
import org.jenkinsci.plugins.cloudstats.CloudStatistics
import org.jenkinsci.plugins.cloudstats.PhaseExecution
import org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity
import org.kohsuke.stapler.Stapler

import java.text.DateFormat
import java.text.SimpleDateFormat

import static hudson.Util.getTimeSpanString

def l = namespace(lib.LayoutTagLib)
def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
ProvisioningActivity activity = my

def request = Stapler.currentRequest2
String url = request.findAncestor(activity).url
// among the cloud's pages when reached from its tab
CloudAction action = request.findAncestorObject(CloudAction)

DateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
long now = System.currentTimeMillis()
def colors = [(ProvisioningActivity.Status.OK): "blue", (ProvisioningActivity.Status.WARN): "yellow",
              (ProvisioningActivity.Status.FAIL): "red"]

def body = {
    st.adjunct(includes: "lib.cloudstats.cloudstats")
    if (action != null) {
        l.'app-bar'(title: activity.name ?: activity.id.toString(), headingLevel: "h2")
    }
    div(class: "jenkins-details jenkins-!-margin-bottom-3") {
        // the cloud and template as chips, the cloud's linking to its statistics while it exists
        def cloud = app.getCloud(activity.id.cloudName)
        if (cloud == null) {
            span(class: "jenkins-badge cloud-stats-chip") {
                l.icon(src: "symbol-cloud")
                text(activity.id.cloudName)
            }
        } else {
            a(class: "jenkins-badge cloud-stats-chip", href: "${rootURL}/${cloud.url}cloud-stats/") {
                l.icon(src: "symbol-cloud")
                text(activity.id.cloudName)
            }
        }
        if (activity.id.templateName != null) {
            span(class: "jenkins-badge cloud-stats-chip") {
                l.icon(src: "symbol-details")
                text(activity.id.templateName)
            }
        }
        span(class: "jenkins-details__item", tooltip: df.format(activity.started),
                "Started ${getTimeSpanString(now - activity.startedTimestamp)} ago")
    }

    section(class: "jenkins-section") {
        h2(class: "jenkins-section__title", "Phases")
        div(class: "jenkins-item-list") {
            for (ProvisioningActivity.Phase phase : ProvisioningActivity.Phase.values()) {
                PhaseExecution execution = activity.getPhaseExecution(phase)
                if (execution == null) {
                    continue
                }
                boolean completed = phase == ProvisioningActivity.Phase.COMPLETED
                long duration = completed ? 0 : activity.getDuration(execution)
                String icon = "symbol-status-${colors[execution.status]}${duration < 0 ? '-anime' : ''}"
                div(class: "jenkins-item-list__item cloud-stats-attempt") {
                    div(class: "jenkins-item-list__item__details") {
                        div(class: "cloud-stats-attempt__icon") {
                            l.icon(src: icon, alt: execution.status.toString())
                        }
                        div(class: "jenkins-item-list__item__details__text") {
                            span(class: "jenkins-item-list__item__label",
                                    phase.name().toLowerCase(Locale.ENGLISH).capitalize())
                            div(class: "jenkins-item-list__item__description jenkins-details") {
                                span(class: "jenkins-details__item", tooltip: df.format(execution.started),
                                        "${completed ? 'At' : 'Started'} " +
                                                "${getTimeSpanString(now - execution.startedTimestamp)} ago")
                                if (!completed) {
                                    span(class: "jenkins-details__item",
                                            "${duration < 0 ? 'Running for' : 'Took'} ${getTimeSpanString(Math.abs(duration))}")
                                }
                            }
                            for (PhaseExecutionAttachment attachment : execution.attachments) {
                                String color = attachment.status == ProvisioningActivity.Status.FAIL ? "jenkins-!-error-color"
                                        : attachment.status == ProvisioningActivity.Status.WARN ? "jenkins-!-warning-color"
                                        : "jenkins-!-text-color-secondary"
                                div(class: "cloud-stats-attempt__attachment") {
                                    span(class: "cloud-stats-attempt__problem ${color}", tooltip: attachment.title,
                                            attachment.title)
                                    // the whole of it, such as a stack trace, on a page of its own
                                    String urlName = execution.getUrlName(attachment)
                                    if (urlName != null) {
                                        a(class: "cloud-stats-attempt__more", href: "${url}/phase/${phase}/${urlName}/",
                                                attachment instanceof PhaseExecutionAttachment.ExceptionAttachment
                                                        ? "Stack trace" : "Details")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

if (action != null) {
    l.'cloud-subpage'([cloud: action.cloud], body)
} else {
    l.'settings-subpage'([managementLink: CloudStatistics.get(), permission: CloudStatistics.get().requiredPermission,
            description: '', title: activity.name ?: activity.id.toString()], body)
}
