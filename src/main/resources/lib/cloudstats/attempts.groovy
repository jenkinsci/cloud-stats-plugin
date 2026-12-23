/**
 * List provisioning attempts in tabular form.
 *
 * @param stats An instance of CloudStatistics.
 * @param activities A collection of activities to display.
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

// Pull vars from binding into script for type safety / code assistance
CloudStatistics cs = stats
Collection<ProvisioningActivity> acts = activities
Jenkins j = app
// optional: pages about one cloud leave its name out
boolean showCloud = context.getVariable("showCloud") != false

style("""
        #cloud-stat-grid {
         
        }

        td.status-WARN {
            background-color: #FFBA93;
        }

        tr.status-WARN {
            background-color: #B2F5A8;
        }

        td.status-FAIL {
            background-color: #FF8B8F;
        }

        tr.status-FAIL {
            background-color: #FFB4B1;
        }

        .status-OK {
            background-color: #B2F5A8;
        }

        #cloud-stat-grid ul {
            margin: 0;
            padding-left: 4em;
        }
""")
table(class: "sortable jenkins-table", id: "cloud-stat-grid") {
  thead {
    tr {
      if (showCloud) {
        th("Cloud")
      }
      th("Template"); th("Name"); th("Started"); th("Provisioning"); th("Launch"); th("Operation");
      th("Completed")
    }
  }

  DateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")

  String[] computerNames = j.getComputers().collect { it.name }
  tbody {
  acts.reverseEach { ProvisioningActivity activity ->
    def activityStatus = activity.status
    tr("class": "status-${activityStatus}") {
      if (showCloud) {
        td(activity.id.cloudName)
      }
      td(activity.id.templateName)
      td {
        def n = activity.name
        if (computerNames.contains(n)) {
          a(href: rootURL + "/computer/" + n + "/") { text(n) }
        } else {
          text(n)
        }
      }
      PhaseExecution provisioningExecution = activity.getPhaseExecution(ProvisioningActivity.Phase.PROVISIONING)
      td(data: provisioningExecution.startedTimestamp) {
        text(df.format(provisioningExecution.started))
      }
      for (ProvisioningActivity.Phase phase : ProvisioningActivity.Phase.values()) {
        PhaseExecution execution = activity.getPhaseExecution(phase)
        if (execution == null) {
          td() // empty cell
          continue
        }

        String content
        long data
        if (execution.phase != ProvisioningActivity.Phase.COMPLETED) {
          def duration = activity.getDuration(execution)
          data = Math.abs(duration)
          content = getTimeSpanString(data)
          if (duration < 0) {
            content += " and counting"
          }
        } else {
          content = df.format(execution.started)
          data = execution.startedTimestamp
        }

        def attrs = ["data": data]
        if (execution.status.ordinal() >= activityStatus.ordinal()) {
          attrs["class"] = "status-${execution.status}"
        }
        td(attrs) {
          text(content)
          if (!execution.attachments.isEmpty()) {
            ul {
              for (PhaseExecutionAttachment attachment : execution.attachments) {
                li {
                  def url = cs.getUrl(activity, execution, attachment)
                  if (url == null) {
                    text(attachment.title)
                  } else {
                    // It is OK to shorten the text as we have the whole page for the details
                    a(href: rootURL + url) { text(attachment.displayName) }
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
}
