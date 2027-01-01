# Cloud Statistics Plugin

[![Jenkins Plugin](https://img.shields.io/jenkins/plugin/v/cloud-stats.svg)](https://plugins.jenkins.io/cloud-stats)
[![Jenkins Plugin Installs](https://img.shields.io/jenkins/plugin/i/cloud-stats.svg?color=blue)](https://plugins.jenkins.io/cloud-stats)
[![Jenkins](https://img.shields.io/badge/Jenkins-2.479.1%2B-blue?logo=jenkins&logoColor=white)](https://plugins.jenkins.io/cloud-stats)
[![Release date](https://img.shields.io/github/release-date/jenkinsci/cloud-stats-plugin.svg)](https://github.com/jenkinsci/cloud-stats-plugin/releases/latest)

[![Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins/cloud-stats-plugin/master)](https://ci.jenkins.io/job/Plugins/job/cloud-stats-plugin/job/master/)
[![cd](https://github.com/jenkinsci/cloud-stats-plugin/actions/workflows/cd.yaml/badge.svg)](https://github.com/jenkinsci/cloud-stats-plugin/actions/workflows/cd.yaml)
[![Jenkins Security Scan](https://github.com/jenkinsci/cloud-stats-plugin/actions/workflows/jenkins-security-scan.yml/badge.svg)](https://github.com/jenkinsci/cloud-stats-plugin/actions/workflows/jenkins-security-scan.yml)

[![Open issues](https://img.shields.io/github/issues/jenkinsci/cloud-stats-plugin.svg)](https://github.com/jenkinsci/cloud-stats-plugin/issues)

Track and report on cloud agent provisioning in Jenkins.

The plugin records what cloud plugins do when they provision agents, from the provisioning request through launch, operation and deletion, and shows it on **Manage Jenkins > Cloud Statistics**. Failures are kept with their exceptions and logs, so it's easy to see which cloud or template keeps failing and why. The same data is available to other plugins through an API and over the Jenkins remote API.

A provisioning plugin has to integrate with this plugin for its activity to be tracked. See [Integrating a cloud plugin](#integrating-a-cloud-plugin) below.

## Installation and downloads

The plugin is used by more than 35,000 Jenkins installations (see the installs badge above for the live count).

- Install it from **Manage Jenkins > Plugins** by searching for "Cloud Statistics".
- With the plugin installation manager: `jenkins-plugin-cli --plugins cloud-stats`
- Download the latest `.hpi` directly: [cloud-stats.hpi](https://updates.jenkins.io/latest/cloud-stats.hpi)
- All released versions: [update center archive](https://updates.jenkins.io/download/plugins/cloud-stats/)

## Requirements

- Jenkins 2.479.1 or newer.
- A cloud plugin that integrates with cloud-stats, otherwise there's nothing to record.

## How it works

- The plugin tracks the N most recent provisioning activities. One such
activity covers the whole lifecycle from provisioning to agent deletion.

- The activities have 4 hard-coded phases: `provisioning`, `launching`,
`operating` and `completed`. Operation starts with first successful launch and
ends with agent deletion (it is the only productive phase). The activity
is completed once the agent is gone and the activity is effectively a
history.

- Each phase execution tracks start time and a list of attachments. The attachment
is extensible and can be a mere piece of html, hyperlink or a model object with
URL subspace. This is to attach and present any kind of information: logs, exceptions,
etc.

- Each attachment has a state: `ok`, `warn` or `fail`. The worst of all
attached states is propagated to the phase execution and activity level. (If
an agent fails to launch, an exception will be attached explaining why the
launch phase and thus the whole activity has failed).

## Remote API

The plugin exposes the collected provisioning activities through the
standard Jenkins remote API from the Cloud Statistics management page.

The API is available under both of the following URL forms:

- Management page route:
  - JSON: `/manage/cloud-stats/api/json?depth=2`
  - XML: `/manage/cloud-stats/api/xml?depth=2`
- Direct cloud-stats route:
  - JSON: `/cloud-stats/api/json?depth=2`
  - XML: `/cloud-stats/api/xml?depth=2`

These routes expose the same data; if you are linking from the Jenkins
management UI, use the management page route, and if you are querying the
plugin endpoint directly, use the direct cloud-stats route.

The exported data includes provisioning activity identifiers and names,
timestamps, current phase, overall status, phase execution details, and
attachments such as provisioning errors and exception stack traces.

Use `depth=2` to include nested phase executions and their attachments in the
response.

## Integrating a cloud plugin

In order for cloud-stats plugin to recognize provisioning activity to track,
plugins are expected to do the following:

- Make `PlannedNode`, `Computer` and `Node` implement `TrackedItem`. The interface
provides a single method to connect all those using a dedicated `Id` instance. The
instance holds some necessary data to connect it back to the cloud/template
responsible for provisioning and works as a unique fingerprint identifying a single provisioning
activity. Therefore, `PlannedNode`, `Computer` and `Node` are expected to provide
the same instance of the `Id`. Note that there is a convenient abstract class
`TrackedPlannedNode` that creates the `Id` so a plugin merely needs to pass it around.

- In case there is a way to provision agents that does not go through Jenkins
core (`NodeProvisioner`), plugins are expected to notify cloud-stats about such
activity. This often happens when agents are provisioned manually in the Jenkins UI.
Provided the agent gets attached to Jenkins, cloud-stats will track it just fine from launching
phase on without any explicit notifications from a provisioning plugin.

- Optionally, a plugin can attach any kind of information to any phase.
cloud-stats is generally able to attach an exception in case of a failed launch or provisioning
(with the exception mentioned above). Though a plugin may want to attach logs, outputs,
link to external services, etc.

- To keep the full output of preparing and launching an agent, not just the final exception,
attach a `PhaseExecutionAttachment.LogAttachment` and write to its listener. Only the last 64 KB
are kept (`-Dorg.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment$LogAttachment.maxChars=...`
to change it), and the log shows up as a link on the activity's phase.

```java
LogAttachment log = new LogAttachment("Provisioning log");
CloudStatistics.get().attach(activity, ProvisioningActivity.Phase.PROVISIONING, log);
TaskListener listener = log.getListener();
listener.getLogger().println("Creating instance from snapshot " + snapshotId);
```

## Reporting issues

Please open a [GitHub issue](https://github.com/jenkinsci/cloud-stats-plugin/issues) with your Jenkins and plugin versions, the cloud plugin you use and what you see on the Cloud Statistics page. Older reports from the Jenkins Jira were imported into GitHub issues. Security issues should be reported as described in the [Jenkins security policy](https://www.jenkins.io/security/reporting/).

## Contributing

Pull requests are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md). Please link the issue your change fixes and include a test where you can. The general [Jenkins plugin contribution guide](https://www.jenkins.io/participate/code/) applies as well.

## Maintainers

- Srinivas Chippagiri ([@cvas22](https://github.com/cvas22))

### Emeritus maintainers

Thanks to everyone who maintained this plugin before:

- Oliver Gondža ([@olivergondza](https://github.com/olivergondza)), who created the plugin
- Mark Waite ([@MarkEWaite](https://github.com/MarkEWaite))
- Pedro ([@pnag90](https://github.com/pnag90))

## License

[MIT License](LICENSE.txt)
