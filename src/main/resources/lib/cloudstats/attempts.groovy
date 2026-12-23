/**
 * List provisioning attempts, the most recent first, with tabs to show only some of them.
 *
 * @param stats An instance of CloudStatistics.
 * @param activities A collection of activities to display.
 * @param base The URL of the statistics page the activities' own pages are under, relative to the root URL and
 *        ending in a slash: manage/cloud-stats/ by default, or a cloud's tab under manage/.
 * @param showCloud Whether to show each activity's cloud, by default true; false on the pages of one cloud.
 * @param filters Whether to show the tabs that filter the attempts, by default true.
 */
package lib.cloudstats

import org.jenkinsci.plugins.cloudstats.CloudStatistics
import org.jenkinsci.plugins.cloudstats.PhaseExecution
import org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity

import java.text.DateFormat
import java.text.SimpleDateFormat

import static hudson.Util.getTimeSpanString

def l = namespace(lib.LayoutTagLib)
def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
CloudStatistics cs = stats
Collection<ProvisioningActivity> acts = activities
String baseUrl = context.getVariable("base") ?: "manage/cloud-stats/"
boolean showCloud = context.getVariable("showCloud") != false
boolean showFilters = context.getVariable("filters") != false

st.adjunct(includes: "lib.cloudstats.cloudstats")

DateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
long now = System.currentTimeMillis()

// what a filter tab matches: failed, warning, running or succeeded
def kindOf = { ProvisioningActivity a ->
    if (a.status == ProvisioningActivity.Status.FAIL) {
        return "failed"
    }
    if (a.status == ProvisioningActivity.Status.WARN) {
        return "warning"
    }
    return a.currentPhase == ProvisioningActivity.Phase.COMPLETED ? "succeeded" : "running"
}
def icons = [failed: "symbol-status-red", warning: "symbol-status-yellow", running: "symbol-status-blue-anime",
             succeeded: "symbol-status-blue"]
def descriptions = [failed: "Failed", warning: "Succeeded with warnings", running: "In progress",
                    succeeded: "Succeeded"]
def kinds = acts.groupBy(kindOf)

// a row's content, then a chevron to show that the row opens a page
def chevronAfter = { Closure content ->
    content()
    div(class: "jenkins-item-list__item__actions cloud-stats-attempt__chevron") {
        l.icon(src: "symbol-chevron-forward")
    }
}

if (acts.empty) {
    l.notice(title: "No provisioning attempts", icon: "symbol-cloud")
    return
}

div(class: "cloud-stats-attempts") {
    if (showFilters) {
        div(class: "jenkins-tabs cloud-stats-attempts__filters", role: "group", "aria-label": "Filter the attempts") {
            [["all", "All"], ["failed", "Failed"], ["warning", "Warnings"], ["running", "In progress"]].each { k, label ->
                int count = k == "all" ? acts.size() : (kinds[k]?.size() ?: 0)
                a(href: "?attempts=${k}", class: "jenkins-tabs__tab" + (k == "all" ? " jenkins-tabs__tab--selected" : ""),
                        "data-filter": k) {
                    span(class: "jenkins-tabs__label", "data-label": label, label)
                    if (k != "all" && count > 0) {
                        span(class: "jenkins-badge", count)
                    }
                }
            }
        }
    }

    div(class: "jenkins-item-list") {
        // the most recent first
        acts.sort(false) { -it.startedTimestamp }.each { ProvisioningActivity activity ->
            String kind = kindOf(activity)
            String activityUrl = "${rootURL}/${baseUrl}activity/${activity.id.fingerprint}/"
            div(class: "jenkins-item-list__item cloud-stats-attempt", "data-kind": kind) {
                chevronAfter {
                div(class: "jenkins-item-list__item__details") {
                    div(class: "cloud-stats-attempt__icon", tooltip: descriptions[kind]) {
                        l.icon(src: icons[kind], alt: descriptions[kind])
                    }
                    div(class: "jenkins-item-list__item__details__text") {
                        a(class: "jenkins-item-list__item__label", href: activityUrl, activity.name ?: activity.id.toString())
                        div(class: "jenkins-item-list__item__description jenkins-details") {
                            String where = showCloud ? activity.id.cloudName : null
                            if (activity.id.templateName != null) {
                                where = where == null ? activity.id.templateName : "${where} / ${activity.id.templateName}"
                            }
                            if (where != null) {
                                span(class: "jenkins-details__item", where)
                            }
                            span(class: "jenkins-details__item", tooltip: df.format(activity.started),
                                    "Started ${getTimeSpanString(now - activity.startedTimestamp)} ago")
                            // how long each phase took, or has taken so far
                            for (ProvisioningActivity.Phase phase : ProvisioningActivity.Phase.values()) {
                                PhaseExecution execution = activity.getPhaseExecution(phase)
                                if (execution == null || phase == ProvisioningActivity.Phase.COMPLETED) {
                                    continue
                                }
                                long duration = activity.getDuration(execution)
                                String name = phase.name().toLowerCase(Locale.ENGLISH).capitalize()
                                span(class: "jenkins-details__item",
                                        "${name} ${getTimeSpanString(Math.abs(duration))}${duration < 0 ? ' so far' : ''}")
                            }
                        }
                        // the problems, one line each: the whole of each in its tooltip and on the attempt's page
                        activity.phaseExecutions.values().each { PhaseExecution execution ->
                            if (execution == null) {
                                return
                            }
                            for (PhaseExecutionAttachment attachment : execution.attachments) {
                                if (attachment.status == ProvisioningActivity.Status.OK) {
                                    continue
                                }
                                String color = attachment.status == ProvisioningActivity.Status.FAIL ? "error" : "warning"
                                // the whole of it is on the activity's page
                                div(class: "cloud-stats-attempt__problem jenkins-!-${color}-color", tooltip: attachment.title,
                                        attachment.title)
                            }
                        }
                    }
                }
                }
            }
        }
    }
    if (showFilters) {
        l.notice(title: "No attempts match", icon: "symbol-cloud", clazz: "cloud-stats-attempts__none")
    }
}
