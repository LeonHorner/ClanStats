// The parts of Apache ECharts that ClanStats uses, loaded on demand by HistoryChart.
import { BarChart, LineChart } from 'echarts/charts';
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components';
import { type ECharts, init as initChart, use } from 'echarts/core';
import { SVGRenderer } from 'echarts/renderers';

use([BarChart, LineChart, GridComponent, LegendComponent, TooltipComponent, SVGRenderer]);

export function init(element: HTMLElement): ECharts {
  return initChart(element, undefined, { renderer: 'svg' });
}

const observers = new WeakMap<HTMLElement, ResizeObserver>();

/** Resizes a chart with its element. */
export function observeSize(element: HTMLElement, chart: ECharts): void {
  if (!observers.has(element)) {
    const observer = new ResizeObserver(() => {
      chart.resize();
    });
    observer.observe(element);
    observers.set(element, observer);
  }
}
