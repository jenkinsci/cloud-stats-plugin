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

package org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment

import org.jenkinsci.plugins.cloudstats.CloudAction
import org.jenkinsci.plugins.cloudstats.CloudStatistics
import org.jenkinsci.plugins.cloudstats.PhaseExecution
import org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity
import org.kohsuke.stapler.Stapler

def l = namespace(lib.LayoutTagLib)
def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
PhaseExecutionAttachment attachment = my

def request = Stapler.currentRequest2
def activity = request.findAncestor(ProvisioningActivity)
PhaseExecution execution = request.findAncestorObject(PhaseExecution)
// among the cloud's pages when reached from its tab
CloudAction action = request.findAncestorObject(CloudAction)

def body = {
    st.adjunct(includes: "lib.cloudstats.cloudstats")
    if (action != null) {
        l.'app-bar'(title: attachment.displayName, headingLevel: "h2")
    }
    div(class: "jenkins-details jenkins-!-margin-bottom-3") {
        if (activity != null) {
            a(class: "jenkins-details__item", href: "${activity.url}/", activity.object.name)
        }
        if (execution != null) {
            span(class: "jenkins-details__item", execution.phase.name().toLowerCase(Locale.ENGLISH).capitalize())
        }
    }
    st.include(page: "_index", optional: true)
}

if (action != null) {
    l.'cloud-subpage'([cloud: action.cloud], body)
} else {
    l.'settings-subpage'([managementLink: CloudStatistics.get(), permission: CloudStatistics.get().requiredPermission,
            description: '', title: attachment.displayName], body)
}
