/**
 * Property Broker Admin — Audit Log 30-Day Summary Dashboard (D3.js)
 * Visualizes frequency of admin actions (edits, creates, status changes, verifications,
 * role updates, pass changes, settings, and deletions) over the last 30 days.
 */
import { escapeHtml } from "./firebase-config.js";

const WINDOW_DAYS = 30;

const ACTION_BUCKETS = [
  { key: "PROPERTY_EDIT", label: "Property Edits", category: "edits", entity: "PROPERTY", color: "#2563eb" },
  { key: "PROPERTY_STATUS", label: "Status Changes", category: "status", entity: "PROPERTY", color: "#d97706" },
  { key: "PROPERTY_CREATE", label: "Listings Created", category: "edits", entity: "PROPERTY", color: "#059669" },
  { key: "PROPERTY_VERIFY", label: "Listing Verifications", category: "status", entity: "PROPERTY", color: "#0ea5e9" },
  { key: "USER_VERIFY", label: "User Verifications", category: "status", entity: "USER", color: "#14b8a6" },
  { key: "USER_SUSPEND", label: "User Suspensions", category: "removals", entity: "USER", color: "#e11d48" },
  { key: "USER_ROLE", label: "Role Updates", category: "status", entity: "USER", color: "#7c3aed" },
  { key: "PASS_GRANT", label: "Pass Grants", category: "status", entity: "MEMBERSHIP", color: "#10b981" },
  { key: "SETTINGS_UPDATE", label: "Settings Edits", category: "edits", entity: "SETTINGS", color: "#4f46e5" },
  { key: "REMOVALS", label: "Deletes & Revokes", category: "removals", entity: "ALL", color: "#dc2626" }
];

const REMOVAL_ACTIONS = new Set(["PROPERTY_DELETE", "USER_DELETE", "PASS_REVOKE", "CHAT_DELETE"]);

function toDateSafe(ts) {
  if (!ts) return null;
  if (typeof ts.toDate === "function") return ts.toDate();
  if (typeof ts.toMillis === "function") return new Date(ts.toMillis());
  if (typeof ts === "number") return new Date(ts);
  if (typeof ts === "object" && typeof ts.seconds === "number") {
    return new Date(ts.seconds * 1000);
  }
  const d = new Date(ts);
  return Number.isNaN(d.getTime()) ? null : d;
}

function toDayKey(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function formatDayLabel(date) {
  return date.toLocaleDateString("en-IN", { day: "2-digit", month: "short" });
}

function getCssVar(name, fallback) {
  const val = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  return val || fallback;
}

export class AuditAnalyticsManager {
  constructor({ onSelectEntityFilter } = {}) {
    this.onSelectEntityFilter = onSelectEntityFilter;
    this.lastLogs = [];
    this.tooltip = null;
    this.resizeTimer = null;

    window.addEventListener("resize", () => {
      clearTimeout(this.resizeTimer);
      this.resizeTimer = setTimeout(() => {
        const settingsView = document.getElementById("view-settings");
        const auditPanel = document.getElementById("settings-panel-audit");
        if (
          settingsView &&
          !settingsView.classList.contains("hidden") &&
          auditPanel &&
          !auditPanel.classList.contains("hidden")
        ) {
          this.render(this.lastLogs);
        }
      }, 150);
    });
  }

  ensureTooltip() {
    if (this.tooltip) return this.tooltip;
    let el = document.getElementById("d3-analytics-tooltip");
    if (!el) {
      el = document.createElement("div");
      el.id = "d3-analytics-tooltip";
      el.className = "d3-tooltip hidden";
      document.body.appendChild(el);
    }
    this.tooltip = el;
    return el;
  }

  showTooltip(event, html) {
    const tip = this.ensureTooltip();
    tip.innerHTML = html;
    tip.classList.remove("hidden");
    const pad = 14;
    const x = Math.min(window.innerWidth - tip.offsetWidth - pad, event.clientX + pad);
    const y = Math.max(pad, event.clientY - tip.offsetHeight - pad);
    tip.style.left = `${Math.max(pad, x)}px`;
    tip.style.top = `${y}px`;
  }

  hideTooltip() {
    if (this.tooltip) this.tooltip.classList.add("hidden");
  }

  computeSummary(auditLogs = []) {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const startMs = today.getTime() - (WINDOW_DAYS - 1) * 24 * 60 * 60 * 1000;

    const days = [];
    const byDay = new Map();
    for (let i = WINDOW_DAYS - 1; i >= 0; i--) {
      const dt = new Date(today);
      dt.setDate(today.getDate() - i);
      const key = toDayKey(dt);
      const bucket = {
        key,
        date: dt,
        label: formatDayLabel(dt),
        edits: 0,
        status: 0,
        removals: 0,
        total: 0
      };
      days.push(bucket);
      byDay.set(key, bucket);
    }

    const bucketCounts = new Map(ACTION_BUCKETS.map((b) => [b.key, { ...b, count: 0 }]));
    let total30d = 0;
    let editsCount = 0;
    let statusCount = 0;
    let removalsCount = 0;

    auditLogs.forEach((entry) => {
      const dt = toDateSafe(entry?.createdAt);
      if (!dt || dt.getTime() < startMs) return;

      const dayBucket = byDay.get(toDayKey(dt));
      const action = String(entry?.action || "");
      const bucketKey = REMOVAL_ACTIONS.has(action) ? "REMOVALS" : action;
      const matched = bucketCounts.get(bucketKey);

      total30d += 1;
      if (matched) {
        matched.count += 1;
        if (matched.category === "edits") {
          editsCount += 1;
          if (dayBucket) dayBucket.edits += 1;
        } else if (matched.category === "status") {
          statusCount += 1;
          if (dayBucket) dayBucket.status += 1;
        } else {
          removalsCount += 1;
          if (dayBucket) dayBucket.removals += 1;
        }
      } else {
        statusCount += 1;
        if (dayBucket) dayBucket.status += 1;
      }

      if (dayBucket) dayBucket.total += 1;
    });

    const actionBars = [...bucketCounts.values()].sort((a, b) => b.count - a.count);
    const peakDay = days.reduce((best, d) => (d.total > best.total ? d : best), { label: "—", total: 0 });

    return {
      total30d,
      editsCount,
      statusCount,
      removalsCount,
      peakDay,
      actionBars,
      days
    };
  }

  render(auditLogs = []) {
    this.lastLogs = auditLogs || [];
    const summary = this.computeSummary(this.lastLogs);
    this.updateKpis(summary);

    if (typeof window.d3 === "undefined") {
      ["chart-audit-actions", "chart-audit-daily"].forEach((id) => {
        const el = document.getElementById(id);
        if (el) el.innerHTML = `<div class="empty-state">D3.js library failed to load. Check internet connection.</div>`;
      });
      return;
    }

    this.renderActionFrequencyChart(summary);
    this.renderDailyTrendChart(summary);
  }

  updateKpis(summary) {
    const set = (id, val) => {
      const el = document.getElementById(id);
      if (el) el.textContent = String(val);
    };
    const avgPerDay = (summary.total30d / WINDOW_DAYS).toFixed(1);
    const topAction = summary.actionBars.find((b) => b.count > 0);

    set("au-kpi-total", summary.total30d);
    set(
      "au-kpi-total-sub",
      summary.total30d > 0
        ? `Avg ${avgPerDay}/day • Peak: ${summary.peakDay.total} (${summary.peakDay.label})`
        : "Last 30 days activity"
    );
    set("au-kpi-edits", summary.editsCount);
    set("au-kpi-status", summary.statusCount);
    set("au-kpi-removals", summary.removalsCount);
    set("au-kpi-top-sub", topAction ? `Top: ${topAction.label} (${topAction.count})` : "No edits yet");
  }

  renderActionFrequencyChart(summary) {
    const d3 = window.d3;
    const container = document.getElementById("chart-audit-actions");
    if (!container) return;
    container.innerHTML = "";

    if (summary.total30d === 0) {
      container.innerHTML = `<div class="empty-state">No admin actions recorded in the last 30 days. Actions will chart here live as you edit listings, toggle statuses, or manage users.</div>`;
      return;
    }

    const data = summary.actionBars;
    const width = Math.max(300, container.clientWidth || 500);
    const barHeight = 28;
    const rowGap = 10;
    const margin = { top: 8, right: 48, bottom: 26, left: 126 };
    const innerW = Math.max(120, width - margin.left - margin.right);
    const innerH = data.length * (barHeight + rowGap);
    const height = innerH + margin.top + margin.bottom;

    const muted = getCssVar("--text-muted", "#64748b");
    const textCol = getCssVar("--text", "#0f172a");
    const border = getCssVar("--border", "#e2e8f0");
    const trackBg = getCssVar("--surface-alt", "#f1f5f9");

    const svg = d3
      .select(container)
      .append("svg")
      .attr("width", width)
      .attr("height", height)
      .attr("viewBox", `0 0 ${width} ${height}`)
      .style("display", "block");

    const g = svg.append("g").attr("transform", `translate(${margin.left},${margin.top})`);

    const maxVal = Math.max(3, d3.max(data, (d) => d.count) || 1);
    const x = d3.scaleLinear().domain([0, maxVal]).nice().range([0, innerW]);
    const y = d3
      .scaleBand()
      .domain(data.map((d) => d.label))
      .range([0, innerH])
      .paddingInner(0.26)
      .paddingOuter(0.1);

    // Subtle vertical gridlines
    g.append("g")
      .call(d3.axisBottom(x).ticks(4).tickSize(innerH).tickFormat(""))
      .call((sel) => sel.select(".domain").remove())
      .call((sel) => sel.selectAll("line").attr("stroke", border).attr("stroke-dasharray", "3,3"));

    // X-axis labels
    g.append("g")
      .attr("transform", `translate(0,${innerH})`)
      .call(d3.axisBottom(x).ticks(4).tickFormat(d3.format("d")))
      .call((sel) => sel.select(".domain").attr("stroke", border))
      .call((sel) => sel.selectAll("line").remove())
      .call((sel) => sel.selectAll("text").attr("fill", muted).style("font-size", "11px"));

    // Y-axis action labels
    g.append("g")
      .call(d3.axisLeft(y).tickSize(0).tickPadding(10))
      .call((sel) => sel.select(".domain").remove())
      .call((sel) =>
        sel
          .selectAll("text")
          .attr("fill", textCol)
          .style("font-size", "12px")
          .style("font-weight", "600")
      );

    // Track background bars
    g.selectAll(".audit-bar-track")
      .data(data)
      .enter()
      .append("rect")
      .attr("class", "audit-bar-track")
      .attr("x", 0)
      .attr("y", (d) => y(d.label))
      .attr("width", innerW)
      .attr("height", y.bandwidth())
      .attr("rx", 6)
      .attr("fill", trackBg)
      .attr("opacity", 0.75);

    // Animated frequency bars
    g.selectAll(".audit-bar")
      .data(data)
      .enter()
      .append("rect")
      .attr("class", "audit-bar")
      .attr("x", 0)
      .attr("y", (d) => y(d.label))
      .attr("height", y.bandwidth())
      .attr("rx", 6)
      .attr("fill", (d) => d.color)
      .attr("opacity", (d) => (d.count > 0 ? 0.92 : 0.2))
      .style("cursor", (d) => (d.entity !== "ALL" && d.count > 0 ? "pointer" : "default"))
      .attr("width", 0)
      .on("mousemove", (event, d) => {
        const share = summary.total30d > 0 ? Math.round((d.count / summary.total30d) * 100) : 0;
        const filterHint =
          d.entity !== "ALL" && d.count > 0
            ? `<div style="margin-top:4px;color:#93c5fd;font-size:11px;">Click to filter ${escapeHtml(d.entity)} logs</div>`
            : "";
        this.showTooltip(
          event,
          `<strong>${escapeHtml(d.label)}</strong><br/>` +
            `Count (30d): <strong>${d.count}</strong> (${share}%)` +
            filterHint
        );
      })
      .on("mouseleave", () => this.hideTooltip())
      .on("click", (_, d) => {
        if (d.entity !== "ALL" && d.count > 0 && typeof this.onSelectEntityFilter === "function") {
          this.onSelectEntityFilter(d.entity);
        }
      })
      .transition()
      .duration(420)
      .attr("width", (d) => (d.count > 0 ? Math.max(6, x(d.count)) : 0));

    // Value counts on bar tips
    g.selectAll(".audit-bar-val")
      .data(data)
      .enter()
      .append("text")
      .attr("class", "audit-bar-val")
      .attr("x", (d) => (d.count > 0 ? Math.max(6, x(d.count)) + 8 : 8))
      .attr("y", (d) => y(d.label) + y.bandwidth() / 2 + 4)
      .attr("fill", (d) => (d.count > 0 ? textCol : muted))
      .style("font-size", "12px")
      .style("font-weight", "700")
      .text((d) => String(d.count));
  }

  renderDailyTrendChart(summary) {
    const d3 = window.d3;
    const container = document.getElementById("chart-audit-daily");
    if (!container) return;
    container.innerHTML = "";

    if (summary.total30d === 0) {
      container.innerHTML = `<div class="empty-state">Daily trend will appear once admin activity is logged in the last 30 days.</div>`;
      return;
    }

    const days = summary.days;
    const width = Math.max(300, container.clientWidth || 500);
    const height = 278;
    const margin = { top: 18, right: 18, bottom: 36, left: 38 };
    const innerW = Math.max(120, width - margin.left - margin.right);
    const innerH = height - margin.top - margin.bottom;

    const muted = getCssVar("--text-muted", "#64748b");
    const border = getCssVar("--border", "#e2e8f0");
    const colEdits = "#2563eb";
    const colStatus = "#d97706";
    const colRemovals = "#dc2626";

    const svg = d3
      .select(container)
      .append("svg")
      .attr("width", width)
      .attr("height", height)
      .attr("viewBox", `0 0 ${width} ${height}`)
      .style("display", "block");

    const g = svg.append("g").attr("transform", `translate(${margin.left},${margin.top})`);

    const x = d3
      .scaleBand()
      .domain(days.map((d) => d.key))
      .range([0, innerW])
      .padding(0.28);

    const maxTotal = Math.max(3, d3.max(days, (d) => d.total) || 1);
    const y = d3.scaleLinear().domain([0, maxTotal * 1.15]).nice().range([innerH, 0]);

    // Horizontal gridlines
    g.append("g")
      .call(d3.axisLeft(y).ticks(4).tickSize(-innerW).tickFormat(""))
      .call((sel) => sel.select(".domain").remove())
      .call((sel) => sel.selectAll("line").attr("stroke", border).attr("stroke-dasharray", "3,3"));

    // Stacked series
    const keys = ["edits", "status", "removals"];
    const colorScale = d3.scaleOrdinal().domain(keys).range([colEdits, colStatus, colRemovals]);
    const stacked = d3.stack().keys(keys)(days);

    g.selectAll(".audit-stack-layer")
      .data(stacked)
      .enter()
      .append("g")
      .attr("class", "audit-stack-layer")
      .attr("fill", (d) => colorScale(d.key))
      .selectAll("rect")
      .data((d) => d)
      .enter()
      .append("rect")
      .attr("x", (d) => x(d.data.key))
      .attr("width", Math.max(3, x.bandwidth()))
      .attr("rx", 3)
      .attr("y", innerH)
      .attr("height", 0)
      .transition()
      .duration(420)
      .attr("y", (d) => y(d[1]))
      .attr("height", (d) => Math.max(0, y(d[0]) - y(d[1])));

    // Invisible hover columns for smooth day-level tooltip
    g.selectAll(".audit-day-hit")
      .data(days)
      .enter()
      .append("rect")
      .attr("class", "audit-day-hit")
      .attr("x", (d) => x(d.key))
      .attr("y", 0)
      .attr("width", x.bandwidth())
      .attr("height", innerH)
      .attr("fill", "transparent")
      .on("mousemove", (event, d) => {
        this.showTooltip(
          event,
          `<strong>${escapeHtml(d.label)}</strong><br/>` +
            `Edits &amp; Creates: <strong>${d.edits}</strong><br/>` +
            `Status &amp; Access: <strong>${d.status}</strong><br/>` +
            `Deletes &amp; Revokes: <strong>${d.removals}</strong><br/>` +
            `Total Actions: <strong>${d.total}</strong>`
        );
      })
      .on("mouseleave", () => this.hideTooltip());

    // Y axis
    g.append("g")
      .call(d3.axisLeft(y).ticks(4).tickFormat(d3.format("d")))
      .call((sel) => sel.select(".domain").remove())
      .call((sel) => sel.selectAll("line").remove())
      .call((sel) => sel.selectAll("text").attr("fill", muted).style("font-size", "11px"));

    // X axis (every 5th day + last day)
    const tickStep = Math.max(1, Math.ceil(days.length / 6));
    const tickValues = days
      .filter((_, idx) => idx % tickStep === 0 || idx === days.length - 1)
      .map((d) => d.key);
    const labelByKey = new Map(days.map((d) => [d.key, d.label]));

    g.append("g")
      .attr("transform", `translate(0,${innerH})`)
      .call(d3.axisBottom(x).tickValues(tickValues).tickFormat((k) => labelByKey.get(k) || k))
      .call((sel) => sel.select(".domain").attr("stroke", border))
      .call((sel) => sel.selectAll("line").attr("stroke", border))
      .call((sel) => sel.selectAll("text").attr("fill", muted).style("font-size", "11px"));
  }
}
