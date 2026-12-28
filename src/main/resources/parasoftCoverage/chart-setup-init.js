/* global echartsJenkinsApi */
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('[data-parasoft-chart-configuration]').forEach(dialog => {
        echartsJenkinsApi.configureChart(dialog.dataset.parasoftChartConfiguration);
    });
});
