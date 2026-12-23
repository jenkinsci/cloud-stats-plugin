package org.jenkinsci.plugins.cloudstats.CloudAction

import org.jenkinsci.plugins.cloudstats.ActivityIndex
import org.jenkinsci.plugins.cloudstats.CloudAction
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity

def l = namespace(lib.LayoutTagLib)
def cs = namespace("lib/cloudstats")

// Pull vars from binding into script for type safety / code assistance
CloudAction action = my

ActivityIndex index = action.cloudStatistics.index
def activities = index.forCloud(action.cloud.name)
def problems = activities.findAll { it.status != ProvisioningActivity.Status.OK }

// the numbers, and the most recent few problems: the tab has the rest
l.card(title: action.displayName, expandable: action.urlName) {
    cs.summary(activities: activities, health: index.cloudHealth(action.cloud.name))
    if (!problems.empty) {
        h3(class: "jenkins-section__title", "Recent problems")
        cs.attempts(stats: action.cloudStatistics, activities: problems.sort(false) { -it.startedTimestamp }.take(5),
                base: "${action.cloud.url}${action.urlName}/", showCloud: false, filters: false)
    }
}
