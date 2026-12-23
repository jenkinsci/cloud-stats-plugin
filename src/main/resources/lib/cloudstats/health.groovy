/**
 * A row of a list of clouds or templates: its weather, name and success rates.
 *
 * @param name The name of the cloud or template.
 * @param health Its health.
 * @param href Where its name links to, if anywhere.
 */
package lib.cloudstats

import org.jenkinsci.plugins.cloudstats.Health

def l = namespace(lib.LayoutTagLib)

// read from the context: "health" alone is the class of this script
Health h = context.getVariable("health")
String link = context.getVariable("href")
// the template whose statistics the page shows
boolean selected = context.getVariable("selected") ?: false

Map row = [class: "jenkins-item-list__item"]
if (selected) {
    row = [class: "jenkins-item-list__item cloud-stats-health--selected", "aria-current": "true"]
}
div(row) {
    div(class: "jenkins-item-list__item__details") {
        div(class: "cloud-stats-attempt__icon") {
            l.icon("class": "${h.current.weather.iconClassName} icon-md", alt: h.current.weather.score + "")
        }
        div(class: "jenkins-item-list__item__details__text") {
            if (link == null) {
                // not core's label class: that covers the row, for a link
                span(class: "cloud-stats-label", name)
            } else {
                Map label = [class: "jenkins-item-list__item__label", href: link]
                if (selected) {
                    label.tooltip = "Show all templates"
                }
                a(label, name)
            }
            div(class: "jenkins-item-list__item__description jenkins-details") {
                span(class: "jenkins-details__item", "${h.current} of recent attempts succeeded")
                span(class: "jenkins-details__item", "${h.overall} overall")
                span(class: "jenkins-details__item", "${h.numSamples} attempts")
            }
        }
    }
    // a chevron to show that the row opens a page
    if (link != null) {
        div(class: "jenkins-item-list__item__actions cloud-stats-attempt__chevron") {
            l.icon(src: selected ? "symbol-close" : "symbol-chevron-forward")
        }
    }
}
