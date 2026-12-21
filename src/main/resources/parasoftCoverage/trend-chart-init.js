/*
 * MIT License
 *
 * Copyright (c) 2019 Dr. Ullrich Hafner
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

/* global echartsJenkinsApi */
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('[data-parasoft-trend-proxy]').forEach(chart => {
        const {parasoftTrendProxy, enableLinks, configurationId, setupText} = chart.dataset;
        echartsJenkinsApi.renderConfigurableTrendChart(chart.id, enableLinks, configurationId, window[parasoftTrendProxy]);
        const trendChart = chart.echart;

        // ECharts rebuilds its options when trend data is loaded or the settings change.
        trendChart.on('finished', () => {
            if (trendChart.getOption().toolbox[0].feature.myTool1.title !== setupText) {
                trendChart.setOption({
                    toolbox: {
                        feature: {
                            myTool1: {title: setupText}
                        }
                    }
                });
            }
            trendChart.setOption({
                series: {
                    emphasis: {
                        itemStyle: {color: 'inherit'},
                        lineStyle: {color: 'inherit'}
                    }
                }
            });
        });
    });
});
