/**
 * List provisioning attempts in tabular form.
 *
 * @param stats An instance of CloudStatistics.
 * @param activities A collection of activities to display.
 * @param showCloud Whether to show each activity's cloud, by default true; false on the pages of one cloud.
 */
package lib.cloudstats

import jenkins.model.Jenkins
import org.jenkinsci.plugins.cloudstats.CloudStatistics
import org.jenkinsci.plugins.cloudstats.PhaseExecution
import org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity

import java.text.DateFormat
import java.text.SimpleDateFormat

import static hudson.Util.getTimeSpanString

def st = namespace("jelly:stapler")

// Pull vars from binding into script for type safety / code assistance
CloudStatistics cs = stats
Collection<ProvisioningActivity> acts = activities
Jenkins j = app
// optional: pages about one cloud leave its name out
boolean showCloud = context.getVariable("showCloud") != false

st.adjunct(includes: "lib.cloudstats.attempts-table")

// the semantic colour of each status, which also tints a badge
def colors = [
    (ProvisioningActivity.Status.OK)  : "success",
    (ProvisioningActivity.Status.WARN): "warning",
    (ProvisioningActivity.Status.FAIL): "error",
]

DateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
long now = System.currentTimeMillis()

// a time as "3 hr 2 min ago", with the exact time as a tooltip and the timestamp to sort by
def when = { PhaseExecution execution ->
    td(class: "jenkins-table__cell--no-wrap", data: execution.startedTimestamp) {
        span(tooltip: df.format(execution.started), "${getTimeSpanString(now - execution.startedTimestamp)} ago")
    }
}

table(class: "jenkins-table sortable cloud-stats-attempts", id: "cloud-stat-grid") {
  thead {
    tr {
      th("Status")
      if (showCloud) {
        th("Cloud")
      }
      th("Template"); th("Name"); th("Started"); th("Provisioning"); th("Launch"); th("Operation")
      th("Completed")
    }
  }

  String[] computerNames = j.getComputers().collect { it.name }
  tbody {
  acts.reverseEach { ProvisioningActivity activity ->
    def activityStatus = activity.status
    boolean inProgress = activity.currentPhase != ProvisioningActivity.Phase.COMPLETED
    tr {
      td(class: "jenkins-table__cell--no-wrap", data: activityStatus.ordinal()) {
        if (inProgress && activityStatus == ProvisioningActivity.Status.OK) {
          span(class: "jenkins-badge jenkins-!-accent-color", "In progress")
        } else {
          def label = [OK: "Succeeded", WARN: "Warning", FAIL: "Failed"][activityStatus.name()]
          span(class: "jenkins-badge jenkins-!-${colors[activityStatus]}-color", label)
        }
      }
      if (showCloud) {
        td(class: "jenkins-table__cell--no-wrap", activity.id.cloudName)
      }
      td(class: "jenkins-table__cell--no-wrap", activity.id.templateName)
      td(class: "jenkins-table__cell--no-wrap") {
        def n = activity.name
        if (computerNames.contains(n)) {
          a(href: rootURL + "/computer/" + n + "/") { text(n) }
        } else {
          text(n)
        }
      }
      when(activity.getPhaseExecution(ProvisioningActivity.Phase.PROVISIONING))
      for (ProvisioningActivity.Phase phase : ProvisioningActivity.Phase.values()) {
        PhaseExecution execution = activity.getPhaseExecution(phase)
        if (execution == null) {
          td() // empty cell
          continue
        }
        boolean completed = execution.phase == ProvisioningActivity.Phase.COMPLETED
        // when it completed, otherwise how long the phase took
        def duration = completed ? 0 : activity.getDuration(execution)
        td(data: completed ? execution.startedTimestamp : Math.abs(duration)) {
          div(class: "jenkins-table__cell--no-wrap") {
            if (completed) {
              span(tooltip: df.format(execution.started), "${getTimeSpanString(now - execution.startedTimestamp)} ago")
            } else {
              text(getTimeSpanString(Math.abs(duration)))
              if (duration < 0) {
                span(class: "jenkins-!-text-color-secondary", " so far")
              }
            }
          }
          for (PhaseExecutionAttachment attachment : execution.attachments) {
            // one line each, the whole of it in the tooltip and on the attachment's page
            // a note that is no problem is secondary text, not a success
            String color = attachment.status == ProvisioningActivity.Status.OK
                    ? "text-color-secondary" : "${colors[attachment.status]}-color"
            div(class: "cloud-stats-attempts__attachment jenkins-!-${color}",
                tooltip: attachment.title) {
              def url = cs.getUrl(activity, execution, attachment)
              if (url == null) {
                text(attachment.title)
              } else {
                a(href: rootURL + url) { text(attachment.title) }
              }
            }
          }
        }
      }
    }
  }
  }
}
