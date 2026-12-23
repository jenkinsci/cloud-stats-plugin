/**
 * Cards with the numbers that sum up provisioning attempts: their health, how many there are, how many are in
 * progress and how many failed.
 *
 * @param activities The activities to sum up.
 * @param health Their health.
 * @param href The URL of the page that lists the activities, which the cards link to; by default this page.
 */
package lib.cloudstats

import org.jenkinsci.plugins.cloudstats.Health
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity

def l = namespace(lib.LayoutTagLib)
def st = namespace("jelly:stapler")

Collection<ProvisioningActivity> acts = activities
Health h = health
String list = context.getVariable("href") ?: ""
// more of the query that the cards' links keep, such as the template shown, ending in &
String query = context.getVariable("query") ?: ""

st.adjunct(includes: "lib.cloudstats.cloudstats")

def phases = acts.countBy { it.currentPhase }
int failed = acts.count { it.status == ProvisioningActivity.Status.FAIL }
int inProgress = (phases[ProvisioningActivity.Phase.PROVISIONING] ?: 0) + (phases[ProvisioningActivity.Phase.LAUNCHING] ?: 0)

div(class: "cloud-stats-summary") {
    l.card(title: "Health") {
        div(class: "cloud-stats-summary__stat",
                tooltip: "Recent attempts weigh more. Of all ${h.numSamples}, ${h.overall} succeeded.") {
            l.icon("class": "${h.current.weather.iconClassName} icon-md", alt: h.current.weather.score + "")
            text(h.current)
        }
    }
    l.card(title: "Attempts", expandable: "${list}?${query}attempts=all#cloud-stats-attempts") {
        div(class: "cloud-stats-summary__stat", acts.size())
    }
    l.card(title: "In progress", expandable: "${list}?${query}attempts=running#cloud-stats-attempts") {
        div(class: "cloud-stats-summary__stat", inProgress)
    }
    l.card(title: "Operating") {
        div(class: "cloud-stats-summary__stat", phases[ProvisioningActivity.Phase.OPERATING] ?: 0)
    }
    l.card(title: "Failed", expandable: "${list}?${query}attempts=failed#cloud-stats-attempts") {
        div(class: "cloud-stats-summary__stat" + (failed > 0 ? " jenkins-!-error-color" : ""), failed)
    }
}
