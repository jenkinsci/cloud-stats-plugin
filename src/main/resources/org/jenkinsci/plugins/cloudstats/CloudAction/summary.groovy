package org.jenkinsci.plugins.cloudstats.CloudAction

import hudson.model.HealthReport
import org.jenkinsci.plugins.cloudstats.ActivityIndex
import org.jenkinsci.plugins.cloudstats.CloudAction
import org.jenkinsci.plugins.cloudstats.Health
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity

def l = namespace(lib.LayoutTagLib)
def st = namespace("jelly:stapler")
def cs = namespace("lib/cloudstats")

// Pull vars from binding into script for type safety / code assistance
CloudAction action = my

ActivityIndex index = action.cloudStatistics.index
Health.Report report = index.cloudHealth(action.cloud.name).current
HealthReport hr = report.weather

int provisioning = launching = operating = 0
def noteworthy = []
index.forCloud(action.cloud.name).each {
    if (it.currentPhase == ProvisioningActivity.Phase.PROVISIONING) {
        provisioning++
    } else if (it.currentPhase == ProvisioningActivity.Phase.LAUNCHING) {
        launching++
    } else if (it.currentPhase == ProvisioningActivity.Phase.OPERATING) {
        operating++
    }
    if (it.status != ProvisioningActivity.Status.OK) {
        noteworthy << it
    }
}

l.card(title: action.displayName, expandable: action.urlName) {
    div(class: "cloud-stats-summary") {
        div(class: "cloud-stats-summary__health") {
            l.icon("class": "${hr.iconClassName} icon-lg", alt: hr.score + "")
            div {
                div(class: "jenkins-!-text-color-secondary", "Health")
                b("${report}")
            }
        }
        [["Operating", operating], ["Provisioning", provisioning], ["Launching", launching]].each { String label, int count ->
            div {
                div(class: "jenkins-!-text-color-secondary", label)
                b(count)
            }
        }
    }
    style("""
        .cloud-stats-summary { display: flex; flex-wrap: wrap; gap: 2rem; align-items: center; }
        .cloud-stats-summary__health { display: flex; gap: 0.75rem; align-items: center; }
    """)
    if (!noteworthy.empty) {
        // the most recent few: the tab has the rest
        h3(class: "jenkins-!-margin-top-3", "Recent problems")
        cs.attempts(activities: noteworthy.takeRight(5), stats: action.cloudStatistics, showCloud: false)
    }
}
