"use strict";
{
  const { score, changes } = JSON.parse(document.getElementById("data").textContent);
  const $ = (id) => document.getElementById(id);
  const add = (parent, tag, text = "", className = "") => {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    parent.append(node);
    return node;
  };
  const NAMES = {
    "catalog-service": "Catalog",
    "member-service": "Members",
    "loan-service": "Loans",
    "notice-service": "Notices",
  };
  const name = (service) => NAMES[service] ?? service;
  const words = (items) => new Intl.ListFormat("en").format(items);
  const GROUPS = [
    ["breaking", "Breaks another team, and is blocked"],
    ["harmless", "Breaks nobody, and is let through"],
    ["blind-spot", "Breaks another team, and gets past"],
  ];

  $("blocked").textContent = score.harmfulBlocked;
  $("harmful").textContent = score.harmful;
  $("total").textContent = score.changes;
  $("missed").textContent = score.harmful - score.harmfulBlocked;

  // The map: who asks whom.
  const PLACES = {
    "notice-service": [320, 48],
    "loan-service": [320, 165],
    "catalog-service": [110, 282],
    "member-service": [530, 282],
  };
  const ROUTES = {
    "notice-service>loan-service": ["M320 74V139", 320, 107],
    "notice-service>catalog-service": ["M250 48H110V256", 110, 107],
    "notice-service>member-service": ["M390 48H530V256", 530, 107],
    "loan-service>catalog-service": ["M260 191 165 256", 212, 224],
    "loan-service>member-service": ["M380 191 475 256", 428, 224],
  };
  const svg = (parent, tag, attributes, text = "") => {
    const node = document.createElementNS("http://www.w3.org/2000/svg", tag);
    for (const [key, value] of Object.entries(attributes)) node.setAttribute(key, value);
    node.textContent = text;
    parent.append(node);
    return node;
  };
  const LABELS = { broken: "breaks", checked: "works", missed: "not seen" };

  function drawMap(change) {
    const map = $("map");
    map.querySelectorAll(":scope > :not(title)").forEach((node) => node.remove());
    const states = {};
    for (const pair of change.pairs) {
      const key = `${pair.consumer}>${pair.provider}`;
      if (states[key] !== "broken") states[key] = pair.problems.length ? "broken" : "checked";
    }
    if (change.verdict === "SAFE_IN_ORDER") {
      for (const key of Object.keys(states)) states[key] = "checked";
    }
    if (change.hurts && change.verdict !== "BLOCKED") {
      for (const key of change.missedRoutes) states[key] = "missed";
    }
    const tags = [];
    for (const [key, [path, x, y]] of Object.entries(ROUTES)) {
      svg(map, "path", { d: path, class: states[key] ?? "" });
      if (states[key]) tags.push([states[key], x, y]);
    }
    for (const [state, x, y] of tags) {
      const tag = svg(map, "g", { class: `tag ${state}` });
      svg(tag, "rect", { x: x - 48, y: y - 14, width: 96, height: 28, rx: 14 });
      svg(tag, "text", { x, y: y + 5, class: "note" }, LABELS[state]);
    }
    for (const [service, [x, y]] of Object.entries(PLACES)) {
      const isNew = change.services.includes(service);
      const node = svg(map, "g", { class: isNew ? "new" : "" });
      svg(node, "rect", { x: x - 70, y: y - 26, width: 140, height: 52, rx: 4 });
      svg(node, "text", { x, y: isNew ? y - 1 : y + 6 }, name(service));
      if (isNew) svg(node, "text", { x, y: y + 17, class: "note" }, "changed");
    }
    const parts = Object.entries(states).map(([key, state]) => {
      const [consumer, provider] = key.split(">").map(name);
      return `${consumer} asking ${provider}: ${LABELS[state]}`;
    });
    $("map-text").textContent =
      `Notices asks Loans, Catalog and Members. Loans asks Catalog and Members. ` +
      `Changed: ${words(change.services.map(name))}. ${parts.join(". ")}`;
  }

  const CHECK = {
    BLOCKED: "Do not release",
    SAFE: "Safe to release",
    SAFE_IN_ORDER: "Safe in one order",
  };

  function drawVerdicts(change) {
    const list = $("verdicts");
    list.replaceChildren();
    const missed = change.hurts && change.verdict !== "BLOCKED";
    const rows = [
      ["The team's own tests", "All pass", ""],
      ["Contract check", CHECK[change.verdict], change.verdict === "BLOCKED" ? "stop" : missed ? "miss" : ""],
      ["With everything running", change.hurts ? "Readers are hurt" : "Everything works", change.hurts ? "stop" : ""],
    ];
    for (const [label, text, state] of rows) {
      const item = add(list, "li", "", state);
      add(item, "span", label);
      add(item, "strong", text);
    }
  }

  function drawDetail(change) {
    const impact = $("impact");
    impact.replaceChildren();
    add(impact, "p", change.impact);
    if (change.verdict === "SAFE_IN_ORDER") {
      add(impact, "p", `Release ${change.order.map(name).join(" first, then ")}.`);
    }
    if (change.why) {
      add(impact, "p", `Why it got past: ${change.why}`);
      add(impact, "p", `What to do instead: ${change.instead}`);
    }

    const detail = $("detail");
    detail.replaceChildren();
    const broken = change.pairs.filter((pair) => pair.problems.length);
    if (broken.length) {
      add(detail, "h3", change.verdict === "BLOCKED" ? "What the check reports" : "What breaks in the wrong order");
      const list = add(detail, "ul");
      for (const pair of broken) {
        for (const problem of pair.problems) {
          const version = (value) => (value === "NEW" ? "new" : "released");
          const item = add(
            list,
            "li",
            `The ${version(pair.consumerVersion)} ${name(pair.consumer)} asks the ${version(pair.providerVersion)} ${name(pair.provider)}: ${problem.example}. `,
          );
          for (const line of problem.details) {
            add(item, "br");
            add(item, "code", line);
          }
        }
      }
    }
    if (change.failedJourneys.length) {
      add(detail, "h3", "What fails with everything running");
      const list = add(detail, "ul");
      for (const journey of change.failedJourneys) add(list, "li", journey);
    }
    add(detail, "h3", "The change");
    let file = "";
    for (const edit of change.edits) {
      if (edit.file !== file) add(detail, "p", edit.file, "file");
      file = edit.file;
      const box = add(detail, "pre");
      box.tabIndex = 0;
      box.setAttribute("aria-label", `Change to ${edit.file}`);
      for (const line of edit.before) add(box, "span", `- ${line}`, "minus");
      for (const line of edit.after) add(box, "span", `+ ${line}`, "plus");
    }
  }

  // The list, and the same choice as a menu on small screens.
  const list = $("list");
  const label = add(list, "label", "", "");
  const select = add(label, "select");
  select.id = "change";
  select.setAttribute("aria-label", "Pick a change");
  const buttons = new Map();
  for (const [kind, title] of GROUPS) {
    add(list, "h2", title);
    const group = add(select, "optgroup");
    group.label = title;
    for (const change of changes.filter((item) => item.kind === kind)) {
      const button = add(list, "button", change.title);
      button.type = "button";
      button.addEventListener("click", () => show(change.id, true));
      buttons.set(change.id, button);
      add(group, "option", change.title).value = change.id;
    }
  }
  select.addEventListener("change", () => show(select.value, true));

  function show(id, remember) {
    const change = changes.find((item) => item.id === id) ?? changes[0];
    buttons.forEach((button, key) => button.setAttribute("aria-pressed", key === change.id));
    select.value = change.id;
    $("title").textContent = change.title;
    $("story").textContent = change.story;
    drawMap(change);
    drawVerdicts(change);
    drawDetail(change);
    if (remember) history.replaceState(null, "", `#${change.id}`);
  }

  // Three ways in, one for each kind of result.
  const missed = (item) => item.hurts && item.verdict !== "BLOCKED";
  for (const [text, belongs] of [
    ["harmful changes stopped", (item) => item.hurts && !missed(item)],
    ["harmful changes got past", missed],
    ["harmless changes let through", (item) => !item.hurts && item.verdict !== "BLOCKED"],
  ]) {
    const matching = changes.filter(belongs);
    if (!matching.length) continue;
    const pick = add($("picks"), "button");
    pick.type = "button";
    add(pick, "b", matching.length);
    add(pick, "span", text);
    pick.addEventListener("click", () => {
      show(matching[0].id, true);
      $("card").scrollIntoView({ block: "nearest" });
    });
  }
  addEventListener("hashchange", () => show(location.hash.slice(1), false));
  show(location.hash.slice(1), false);

  // The scoreboard: one box for each change.
  const bars = [
    ["The changed team's own tests", "of the harmful changes stopped", score.harmful - score.harmfulPassedOwnTests, score.harmful],
    ["Contract check", "of the harmful changes stopped", score.harmfulBlocked, score.harmful],
    ["Contract check, false alarms", "of the harmless changes stopped", score.harmlessBlocked, score.harmless],
  ];
  for (const [title, note, hits, total] of bars) {
    const row = add($("bars"), "div", "", "row");
    const head = add(row, "div");
    add(head, "b", title);
    add(head, "small", note);
    const cells = add(row, "div", "", "cells");
    cells.setAttribute("aria-hidden", "true");
    for (let i = 0; i < total; i++) add(cells, "i", "", i < hits ? "hit" : "");
    add(row, "div", `${hits} of ${total}`);
  }

  for (const change of changes.filter(missed)) {
    const item = add($("blind"), "div");
    add(item, "h3", change.title);
    add(item, "p", change.impact);
    add(item, "p", change.why);
    add(item, "p", `Instead: ${change.instead}`);
  }
}
