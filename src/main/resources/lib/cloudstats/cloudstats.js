// Show only the attempts of the selected tab, from the page's query too: ?attempts=failed
function initCloudStatsAttempts() {
  document.querySelectorAll(".cloud-stats-attempts").forEach(initList);
}

function initList(list) {
  const tabs = list.querySelectorAll(".cloud-stats-attempts__filters [data-filter]");
  if (tabs.length === 0) {
    return;
  }
  const show = (filter) => {
    tabs.forEach((tab) => {
      const selected = tab.dataset.filter === filter;
      tab.classList.toggle("jenkins-tabs__tab--selected", selected);
      if (selected) {
        tab.setAttribute("aria-current", "true");
      } else {
        tab.removeAttribute("aria-current");
      }
    });
    let shown = 0;
    list.querySelectorAll(".cloud-stats-attempt").forEach((item) => {
      const match = filter === "all" || item.dataset.filters.split(" ").includes(filter);
      item.hidden = !match;
      shown += match ? 1 : 0;
    });
    list.classList.toggle("cloud-stats-attempts--empty", shown === 0);
  };
  tabs.forEach((tab) => {
    tab.addEventListener("click", (event) => {
      // let the browser open the filter in a new tab or window
      if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
        return;
      }
      event.preventDefault();
      const url = new URL(window.location.href);
      url.searchParams.set("attempts", tab.dataset.filter);
      window.history.replaceState(null, "", url);
      show(tab.dataset.filter);
    });
  });
  const initial = new URLSearchParams(window.location.search).get("attempts");
  if (initial && Array.from(tabs).some((tab) => tab.dataset.filter === initial)) {
    show(initial);
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initCloudStatsAttempts);
} else {
  initCloudStatsAttempts();
}
