(function () {
  const docsData = window.EXPENSELESS_DOCS_DATA || {
    latestVersion: "2.10.0",
    releasesUrl: "https://github.com/jeanchedid19-svg/Expenseless/releases",
    latest: { version: "2.10.0", title: "Expenseless v2.10.0", sections: [], highlights: [] },
    releases: [],
  };

  // 1. Theme Switcher (mirrors Warm Light, Warm Dark, Nothing OS)
  const htmlEl = document.documentElement;
  const themeBtns = document.querySelectorAll("[data-theme-choice]");
  const savedTheme = localStorage.getItem("expenseless_docs_theme") || "warm-light";

  function applyTheme(theme) {
    htmlEl.setAttribute("data-theme", theme);
    localStorage.setItem("expenseless_docs_theme", theme);
    themeBtns.forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.themeChoice === theme);
    });
  }

  applyTheme(savedTheme);
  themeBtns.forEach((btn) => {
    btn.addEventListener("click", () => applyTheme(btn.dataset.themeChoice));
  });

  // 2. Sync Version & Release Header
  const latestVer = docsData.latestVersion || "2.10.0";
  document.getElementById("nav-version-pill").textContent = `v${latestVer}`;
  document.getElementById("hero-apk-badge").textContent = `v${latestVer}`;
  document.getElementById("hero-release-title").textContent =
    (docsData.latest && docsData.latest.title) || `Expenseless v${latestVer}`;

  const downloadBtn = document.getElementById("download-apk-btn");
  downloadBtn.href = `${docsData.releasesUrl}/tag/v${latestVer}`;
  downloadBtn.textContent = `Download v${latestVer} APK`;

  const footerMeta = document.getElementById("footer-meta");
  if (docsData.generatedAt) {
    footerMeta.textContent = `Synced for v${latestVer} (${docsData.generatedAt.slice(0, 10)})`;
  }

  // 3. Interactive Tutorial Steps
  const tutorialSteps = [
    {
      num: "01",
      title: "Interactive Feature Tour, Starter Packs & Setup Hub",
      summary:
        "Preview all 5 app pillars on launch, choose a Clean Neutral Starter (Main Checking + Debit Card) or optional French Ecosystem Pack, customize accounts, and track progress with the Overview Setup Checklist.",
      checklist: [
        "Pick Clean Neutral Starter (day 1) or French Pack (SG, Livret A, Edenred, day 26).",
        "Rename Checking & Vaults directly in Cash Flow or Group 1 of the Setup Hub.",
        "Replay the 5-slide visual tour anytime from Settings without touching your ledger.",
      ],
      dockIndex: 0,
      tabLabel: "TOUR // SETUP HUB",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Step 1 • Template & Checking</div>
          <div class="mock-amount blurred-val">2,000.00 €</div>
          <div style="font-size:0.8rem;color:var(--muted);">Main Checking • Cycle: 1st • Complete Setup (3/5)</div>
          <div class="mock-chip-row">
            <span class="mock-chip active">Neutral Starter</span>
            <span class="mock-chip">French Pack</span>
          </div>
        </div>
        <div class="mock-card">
          <div class="mock-title">Setup Hub & Theme</div>
          <div class="mock-chip-row">
            <span class="mock-chip active">Debit Card</span>
            <span class="mock-chip">Credit Card</span>
            <span class="mock-chip">Rename Vault</span>
          </div>
          <div class="mock-chip-row">
            <span class="mock-chip active">Warm</span>
            <span class="mock-chip">Dark</span>
            <span class="mock-chip">Nothing</span>
          </div>
        </div>
      `,
    },
    {
      num: "02",
      title: "Quick Add, Split-Card & Installments",
      summary:
        "Log expenses in seconds with the floating + button, split a purchase across two cards, or schedule Pay x2 / x3 / x4 slices.",
      checklist: [
        "Tap + or use the Android Quick Settings tile / Home Widget to log.",
        "Assign a card: immediate debit, deferred credit (cutoff & debit day), or meal voucher.",
        "Enable Split-Card (e.g., Edenred + SG) or Pay x3/x4 installment slices.",
        "Tag #TripTag for holidays or mark as NDF (Note de Frais) for work reimbursement.",
      ],
      dockIndex: 1,
      tabLabel: "ACTIVITY // QUICK ADD",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">New Transaction</div>
          <div class="mock-amount blurred-val">84.50 €</div>
          <div class="mock-row"><span>Merchant</span><strong>Monoprix</strong></div>
          <div class="mock-row"><span>Primary Card</span><strong>Edenred (25.00 €)</strong></div>
          <div class="mock-row"><span>Split Remainder</span><strong>SG Debit (59.50 €)</strong></div>
          <div class="mock-chip-row">
            <span class="mock-chip active">Groceries</span>
            <span class="mock-chip">Pay x3</span>
            <span class="mock-chip">#ParisTrip</span>
            <span class="mock-chip">NDF</span>
          </div>
        </div>
      `,
    },
    {
      num: "03",
      title: "Overview, Burn Rate & Privacy Blur",
      summary:
        "Track your remaining cycle budget, safe daily allowance, and top spending categories — with 1-tap Privacy Blur in public.",
      checklist: [
        "Monitor Safe Daily Allowance vs. actual daily burn rate.",
        "Tap the eye icon in the top bar (or enable auto-hide on launch) to blur amounts.",
        "Swipe horizontally across all 4 tabs synced with the Liquid Glass dock.",
      ],
      dockIndex: 0,
      tabLabel: "OVERVIEW // CYCLE",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Cycle Remaining (12 days left)</div>
          <div class="mock-amount blurred-val">918.40 €</div>
          <div style="font-size:0.8rem;color:var(--muted);">
            Safe daily: <strong class="blurred-val">76.53 € / day</strong>
          </div>
          <div class="mock-progress"><span style="width:62%;"></span></div>
        </div>
        <div class="mock-card">
          <div class="mock-title">Category Breakdown</div>
          <div class="mock-row"><span>Groceries</span><strong class="blurred-val">342.10 €</strong></div>
          <div class="mock-row"><span>Dining & Café</span><strong class="blurred-val">189.00 €</strong></div>
          <div class="mock-row"><span>Transport</span><strong class="blurred-val">94.50 €</strong></div>
        </div>
      `,
    },
    {
      num: "04",
      title: "Cash Flow, Livret A Quinzaine & Forecasts",
      summary:
        "Manage checking, regulated savings (Livret A / LDDS), internal transfers, recurring income, and next-cycle cash-flow forecasts.",
      checklist: [
        "Track Livret A / LDDS balances with quinzaine YTD accrued interest estimation.",
        "Log internal transfers (e.g., SG Checking → Livret A) without inflating spending.",
        "Review next-cycle forecast combining expected income, deferred cards, and bills.",
      ],
      dockIndex: 2,
      tabLabel: "CASH FLOW // ACCOUNTS",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Accounts & Liquidity</div>
          <div class="mock-row"><span>SG Checking</span><strong class="blurred-val">2,840.00 €</strong></div>
          <div class="mock-row"><span>Livret A (3.0%)</span><strong class="blurred-val">18,500.00 €</strong></div>
          <div class="mock-row"><span>YTD Quinzaine Interest</span><strong class="blurred-val">+412.50 €</strong></div>
        </div>
        <div class="mock-card">
          <div class="mock-title">Next Cycle Forecast</div>
          <div class="mock-row"><span>Expected Salary</span><strong class="blurred-val">+3,200.00 €</strong></div>
          <div class="mock-row"><span>Deferred AMEX Debit</span><strong class="blurred-val">-640.20 €</strong></div>
          <div class="mock-row"><span>Projected Surplus</span><strong class="blurred-val" style="color:var(--emerald);">+1,410.00 €</strong></div>
        </div>
      `,
    },
    {
      num: "05",
      title: "Investments, 1-Tap DCA & Wealth Tools",
      summary:
        "Track live ETF/stock quotes, target allocation drift, execute 1-Tap DCA, inspect Net Worth History, and simulate 5/10/20Y compounding.",
      checklist: [
        "View Historical Net Worth Curve (6M / 12M / 24M / ALL) with cycle auto-snapshots.",
        "Set per-ticker target % and execute atomic 1-Tap DCA (SG → PEA/CTO + PRU update).",
        "Open the 5/10/20Y Compound Wealth Simulator with inflation & Livret A spillover.",
        "Check French Tax Radar for your PEA 5-year exemption countdown & cap headroom.",
      ],
      dockIndex: 3,
      tabLabel: "INVEST // WEALTH COCKPIT",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Net Worth & 1-Tap DCA</div>
          <div class="mock-amount blurred-val">42,680.00 €</div>
          <div style="font-size:0.78rem;color:var(--emerald);">▲ +4.8% vs last cycle • 12M Curve</div>
          <div class="mock-chip-row">
            <span class="mock-chip active">CW8.PA (68%)</span>
            <span class="mock-chip">PAEEM (18%)</span>
            <span class="mock-chip">1-Tap DCA</span>
          </div>
        </div>
        <div class="mock-card">
          <div class="mock-title">French Tax Radar</div>
          <div class="mock-row"><span>PEA 5Y Exemption</span><strong>412 days left</strong></div>
          <div class="mock-row"><span>Livret A Headroom</span><strong class="blurred-val">4,450.00 €</strong></div>
        </div>
      `,
    },
    {
      num: "06",
      title: "Hubs: Installments, Subscriptions, Loans, Trips & NDF",
      summary:
        "Dedicated bottom-sheet hubs keep multi-month commitments, travel clusters, and reimbursable work expenses cleanly organized.",
      checklist: [
        "Installment Hub: track due/paid slices and trigger early Pay Now settlement.",
        "NDF (Notes de Frais): balance out-of-pocket work charges against reimbursements.",
        "Trip Hub: group expenses by #TripTag for instant per-trip totals.",
        "Subscriptions & Loans: monitor recurring charges and loan amortization.",
      ],
      dockIndex: 1,
      tabLabel: "HUBS // LEDGERS",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Active Hubs</div>
          <div class="mock-row"><span>Installments (Pay x3/x4)</span><strong>2 active • Pay Now</strong></div>
          <div class="mock-row"><span>NDF Work Ledger</span><strong class="blurred-val">185.00 € pending</strong></div>
          <div class="mock-row"><span>#Tokyo2026 Trip</span><strong class="blurred-val">1,420.00 €</strong></div>
          <div class="mock-row"><span>Subscriptions</span><strong class="blurred-val">64.90 € / mo</strong></div>
        </div>
      `,
    },
    {
      num: "07",
      title: "AI Advisors (BYOK), Drive Brief & Backups",
      summary:
        "Keep data 100% local by default, or opt into Gemini Budget/Investment Co-Pilot, Google Drive Brief sync, App Lock, and JSON v7 backups.",
      checklist: [
        "Add your own Google AI Studio key in Settings to unlock Budget & Invest Advisors.",
        "Sync Expenseless_Finance_Brief.md (with 7-day rolling window) to Google Drive.",
        "Export/import full JSON backups (schema v7) or CSV spreadsheets anytime.",
        "Enable Biometric/PIN App Lock and choose exact notification source apps (default: Google Wallet only).",
      ],
      dockIndex: 0,
      tabLabel: "SETTINGS // PRIVACY & AI",
      renderScreen: () => `
        <div class="mock-card">
          <div class="mock-title">Privacy & Optional Sync</div>
          <div class="mock-row"><span>Room SQLite</span><strong>Local-First (v9)</strong></div>
          <div class="mock-row"><span>Biometric / PIN Lock</span><strong>Enabled</strong></div>
          <div class="mock-row"><span>Gemini Advisors (BYOK)</span><strong>Opt-In</strong></div>
          <div class="mock-row"><span>Drive Brief Sync</span><strong>7-Day Window</strong></div>
          <div class="mock-row"><span>JSON Backup</span><strong>Schema v7</strong></div>
        </div>
      `,
    },
  ];

  let activeStepIndex = 0;
  let privacyBlur = false;

  const stepsContainer = document.getElementById("tutorial-steps");
  const phoneFrame = document.getElementById("phone-frame");
  const phoneScreen = document.getElementById("phone-screen");
  const phoneTabLabel = document.getElementById("phone-tab-label");
  const dockSpans = document.querySelectorAll("#phone-dock span");
  const privacyBtn = document.getElementById("privacy-toggle-btn");

  function renderTutorial() {
    stepsContainer.innerHTML = tutorialSteps
      .map(
        (step, idx) => `
      <button class="step-card ${idx === activeStepIndex ? "active" : ""}" data-step-idx="${idx}">
        <div class="step-head">
          <span>${step.title}</span>
          <span class="step-num">${step.num}</span>
        </div>
        <div class="step-body">
          <p>${step.summary}</p>
          <ul class="step-checklist">
            ${step.checklist.map((item) => `<li>${item}</li>`).join("")}
          </ul>
        </div>
      </button>
    `
      )
      .join("");

    const current = tutorialSteps[activeStepIndex];
    phoneTabLabel.textContent = current.tabLabel;
    phoneScreen.innerHTML = current.renderScreen();
    dockSpans.forEach((el) => {
      el.classList.toggle("active", Number(el.dataset.dock) === current.dockIndex);
    });

    stepsContainer.querySelectorAll(".step-card").forEach((card) => {
      card.addEventListener("click", () => {
        activeStepIndex = Number(card.dataset.stepIdx);
        renderTutorial();
      });
    });
  }

  privacyBtn.addEventListener("click", () => {
    privacyBlur = !privacyBlur;
    phoneFrame.classList.toggle("privacy-on", privacyBlur);
    privacyBtn.textContent = privacyBlur ? "👁 Blur: ON" : "👁 Blur: OFF";
  });

  document.getElementById("prev-step-btn").addEventListener("click", () => {
    activeStepIndex = (activeStepIndex - 1 + tutorialSteps.length) % tutorialSteps.length;
    renderTutorial();
  });

  document.getElementById("next-step-btn").addEventListener("click", () => {
    activeStepIndex = (activeStepIndex + 1) % tutorialSteps.length;
    renderTutorial();
  });

  renderTutorial();

  // 4. Feature Explorer
  const features = [
    {
      cat: "Budgeting",
      title: "Custom Payday Cycle (26th–25th)",
      desc: "Aligns monthly budgets with your real salary date, tracking cycle progress, daily burn rate, and safe daily allowance.",
    },
    {
      cat: "Budgeting",
      title: "4-Tab Swipeable Pager & Liquid Glass Dock",
      desc: "Smooth HorizontalPager synced with a floating pill dock across Overview, Activity, Cash Flow, and Invest.",
    },
    {
      cat: "Cards & Hubs",
      title: "Multi-Card & Settlement Awareness",
      desc: "Supports immediate debit cards, deferred credit cards (cutoff & debit day), meal vouchers (Edenred), and Split-Card purchases.",
    },
    {
      cat: "Cards & Hubs",
      title: "Pay x2 / x3 / x4 Installment Hub",
      desc: "Tracks slice-level due/paid schedules across cycles with early Pay Now settlement.",
    },
    {
      cat: "Cards & Hubs",
      title: "NDF (Notes de Frais) & #TripTag Hubs",
      desc: "Reconciles reimbursable work expenses against payouts and clusters travel spending under #TripTag budgets.",
    },
    {
      cat: "Cards & Hubs",
      title: "Subscriptions & Loan Amortization",
      desc: "Dedicated hubs for recurring bills and loan payoff schedules.",
    },
    {
      cat: "Cash Flow",
      title: "Accounts Cockpit & Internal Transfers",
      desc: "Manage checking, savings, and investment vaults with transfers that never distort expense totals.",
    },
    {
      cat: "Cash Flow",
      title: "Livret A / LDDS Quinzaine Interest",
      desc: "Calculates YTD accrued interest using French quinzaine rules and monitors regulated cap headroom.",
    },
    {
      cat: "Cash Flow",
      title: "Next-Cycle Cash-Flow Forecast",
      desc: "Projects surplus by combining expected income, recurring bills, and deferred credit card statements.",
    },
    {
      cat: "Wealth & Tax",
      title: "Historical Net Worth Curve",
      desc: "Auto-captures idempotent cycle-boundary snapshots with 6M / 12M / 24M / ALL interactive Canvas charts.",
    },
    {
      cat: "Wealth & Tax",
      title: "5 / 10 / 20Y Compound Wealth Simulator",
      desc: "Interactive sliders for monthly contribution, equity CAGR, inflation adjustment, and Livret A cap spillover.",
    },
    {
      cat: "Wealth & Tax",
      title: "French Tax Radar & PEA Countdown",
      desc: "Tracks PEA 5-year income-tax exemption countdown, Livret A/LDDS/LEP caps, and fiscal calendar milestones.",
    },
    {
      cat: "Wealth & Tax",
      title: "Live Quotes, Target Drift & 1-Tap DCA",
      desc: "Fetches Yahoo Finance / Finnhub quotes, flags allocation drift, and executes atomic SG → PEA/CTO + PRU updates.",
    },
    {
      cat: "AI & Sync",
      title: "Ask Gemini Advisors (BYOK)",
      desc: "Optional Budget Coach and Investment Co-Pilot powered by your own Google AI Studio API key.",
    },
    {
      cat: "AI & Sync",
      title: "Google Drive Financial Brief Sync",
      desc: "Exports Expenseless_Finance_Brief.md with a rolling 7-day confirmed transaction window via SAF or OAuth.",
    },
    {
      cat: "Privacy & UX",
      title: "3-Option Quick-Capture + Menu",
      desc: "Tap + on Overview, Activity, or Hubs for instant New Transaction, Voice entry, or Camera / Invoice scanning.",
    },
    {
      cat: "Budgeting",
      title: "Customizable Overview & Quick Tools",
      desc: "Reorder or hide Overview sections and pin up to 6 Quick Tools chips, with direct Bill Calendar and Savings Goals links.",
    },
    {
      cat: "Cards & Hubs",
      title: "1-Click NDF PDF Claim Export",
      desc: "Generate accountant-ready A4 PDF claims with HT/TVA/TTC breakdowns, itemized lines, and mileage summaries.",
    },
    {
      cat: "Cash Flow",
      title: "CSV / Bank PDF Statement Import",
      desc: "Import OFX, QIF, mapped CSV (BoursoBank, SG, Revolut, AMEX, Custom), and OCR'd Bank PDF drafts with duplicate review.",
    },
    {
      cat: "Privacy & UX",
      title: "4-Widget Suite & Routine Deep Links",
      desc: "Safe Daily Allowance (progress ring + hide/show toggle), Quick-Log, Category Envelopes, and Net Worth sparkline widgets plus copyable Tasker/Routine URIs.",
    },
    {
      cat: "Privacy & UX",
      title: "Encrypted .exbak Backup (v16)",
      desc: "Optional receipt photo ZIP bundles with AES-256-GCM passphrase encryption and full 32+ table backup/restore.",
    },
    {
      cat: "Privacy & UX",
      title: "Discreet Privacy Blur & App Lock",
      desc: "Top-bar eye toggle (plus auto-hide on launch) and native biometric/PIN lock.",
    },
    {
      cat: "Privacy & UX",
      title: "Widget, Quick Tile, Notification Listener & JSON v7",
      desc: "Log from anywhere with the home widget, Quick Settings tile, or bank notification parser; full CSV/JSON v7 backup.",
    },
    {
      cat: "Wealth & Tax",
      title: "Unified Income Hub (Salary, Tax & Inflows)",
      desc: "One hub for all recurring income: Tab 1 handles Salary (Simple Net or Detailed FR Gross-to-Net & Tax + optional on-device OCR for up to 3 payslips & your avis d'impôt); Tab 2 manages vouchers (Ticket Resto), rent, expected bonuses, freelance inflows, and safety buffer.",
    },
    {
      cat: "Smart Capture",
      title: "Everyday Automation, Smart Card Picker & Receipt Vault",
      desc: "Monthly Payday Routine Wizard, live Best Card recommendation in Add Transaction, automatic recurring bill & price-hike detector in Subscriptions, itemized receipt line-splitting (Personal / NDF / Shared), and Receipt Vault return/warranty tracking.",
    },
    {
      cat: "Cash Flow",
      title: "Quinzaine & Tax-Advantaged Cap Optimizer",
      desc: "14th/29th (Feb 27/28) deposit-timing nudges, missed-interest estimates, and live cap progress meters for Livret A (22 950 €), LDDS (12 000 €), LEP (10 000 €), and PEA (150 000 € contribution cap).",
    },
    {
      cat: "Wealth & Tax",
      title: "Dividend Calendar & Passive Income Tracker",
      desc: "Room-backed dividend ledger with a 12-month received/expected stacked bar chart, per-holding Yield-on-Cost, FX conversion, and PEA (17.2%) vs. CTO (30% PFU) tax-saved breakdown.",
    },
    {
      cat: "Wealth & Tax",
      title: "Broader Asset Classes & Home Equity Link",
      desc: "Track Real Estate, SCPI, PEE/PERCO/PER, Crypto, Assurance-Vie, CTO, and PEA accounts in multi-currency (EUR/USD/GBP/CHF), with linked mortgage Home Equity & LTV% inside the Net Worth Cockpit.",
    },
    {
      cat: "Cards & Hubs",
      title: "Debt Snowball vs. Avalanche Payoff Simulator",
      desc: "Compare Baseline, Snowball, and Avalanche payoff curves across loans (with APR & principal overrides) and BNPL installments — showing interest saved, months saved, debt-free dates, and payoff order.",
    },
    {
      cat: "Privacy & UX",
      title: "SQL-Paged Activity Search & Streaming Backup v20",
      desc: "180 ms debounced SQL-paginated search with Load more in Activity, plus streaming SHA-256-verified JSON/.exbak Backup v20 with 100 MB, depth-32, and NaN/future-schema hardening.",
    },
    {
      cat: "AI & Sync",
      title: "E2EE Shared Household Envelopes & Goals",
      desc: "Optionally sync shared category envelopes and savings goals alongside Split Ledgers using zero-knowledge AES-256-GCM Drive sync, sync scopes, and LWW CRDT conflict resolution.",
    },
    {
      cat: "Privacy & UX",
      title: "Opt-In Local Wi-Fi Web Companion",
      desc: "Open a temporary, QR-authenticated, read-only LAN dashboard directly from your phone — private-IP locked, CSP-hardened, maskable amounts, and auto-stopped on dismiss.",
    },
    {
      cat: "Smart Capture",
      title: "NFC Tag Quick-Log Triggers",
      desc: "Write NDEF URI tags for 1-tap Coffee, Lunch, Scan Receipt, Voice Entry, Travel FX, or custom amount/place/trip deep links with graceful non-NFC fallback.",
    },
    {
      cat: "AI & Sync",
      title: "Ask My Ledger Tools & Proactive Anomaly Alerts",
      desc: "Instant offline read-only ledger tools (Top Merchants, Compare Category, Largest Spends, Anomalies, Velocity) inside Gemini Advisor plus dismissible Overview cash-crunch and duplicate-charge banners.",
    },
    {
      cat: "Privacy & UX",
      title: "Keystore API Key Encryption & Migration Suite",
      desc: "Gemini API keys are encrypted at rest via Android Keystore AES-256-GCM with automatic legacy migration, backed by Room v22 / Backup v21 and automated migration-chain unit tests.",
    },
    {
      cat: "Privacy & UX",
      title: "Selectable Notification Source Apps",
      desc: "Choose which installed apps Expenseless reads payment notifications from (default: Google Wallet only) with search, All | Selected | Finance filters, manual package entry, early drop before reading extras, and 90s cross-app deduplication.",
    },
  ];

  const categories = ["All", ...new Set(features.map((f) => f.cat))];
  let activeCat = "All";
  let searchQuery = "";

  const filtersEl = document.getElementById("feature-filters");
  const gridEl = document.getElementById("feature-grid");
  const searchEl = document.getElementById("feature-search");

  function renderFeatures() {
    filtersEl.innerHTML = categories
      .map(
        (cat) =>
          `<button class="filter-chip ${cat === activeCat ? "active" : ""}" data-cat="${cat}">${cat}</button>`
      )
      .join("");

    filtersEl.querySelectorAll(".filter-chip").forEach((btn) => {
      btn.addEventListener("click", () => {
        activeCat = btn.dataset.cat;
        renderFeatures();
      });
    });

    const q = searchQuery.trim().toLowerCase();
    const filtered = features.filter((f) => {
      const catMatch = activeCat === "All" || f.cat === activeCat;
      const textMatch =
        !q ||
        f.title.toLowerCase().includes(q) ||
        f.desc.toLowerCase().includes(q) ||
        f.cat.toLowerCase().includes(q);
      return catMatch && textMatch;
    });

    if (filtered.length === 0) {
      gridEl.innerHTML = `<div class="feature-card"><p>No features match "${searchQuery}".</p></div>`;
      return;
    }

    gridEl.innerHTML = filtered
      .map(
        (f) => `
      <article class="feature-card">
        <span class="feature-tag">${f.cat}</span>
        <h3>${f.title}</h3>
        <p>${f.desc}</p>
      </article>
    `
      )
      .join("");
  }

  searchEl.addEventListener("input", (e) => {
    searchQuery = e.target.value;
    renderFeatures();
  });

  renderFeatures();

  // 5. Render Release Notes from auto-generated release-data.js
  const releasesContainer = document.getElementById("releases-container");
  const releases =
    docsData.releases && docsData.releases.length > 0 ? docsData.releases : [docsData.latest];

  releasesContainer.innerHTML = releases
    .map((rel, idx) => {
      const itemsHtml =
        rel.sections && rel.sections.length > 0
          ? rel.sections
              .map(
                (sec) => `
            <h4 style="margin:14px 0 8px;font-size:0.95rem;">${sec.heading}</h4>
            <ul class="release-list">
              ${sec.items
                .map(
                  (item) => `
                <li>
                  ${item.text}
                  ${
                    item.subitems && item.subitems.length > 0
                      ? `<ul class="release-list" style="margin-top:4px;">${item.subitems
                          .map((sub) => `<li>${sub}</li>`)
                          .join("")}</ul>`
                      : ""
                  }
                </li>
              `
                )
                .join("")}
            </ul>
          `
              )
              .join("")
          : `<ul class="release-list">${(rel.highlights || [])
              .map((h) => `<li>${h}</li>`)
              .join("")}</ul>`;

      return `
        <article class="release-card">
          <div class="release-top">
            <div>
              <span class="version-pill">v${rel.version}</span>
              ${idx === 0 ? `<span class="version-pill" style="margin-left:6px;">Latest</span>` : ""}
              <h3 style="margin-top:8px;">${rel.title}</h3>
            </div>
            <div style="font-family:var(--font-mono);font-size:0.82rem;color:var(--muted);">
              ${rel.date || ""}
            </div>
          </div>
          ${itemsHtml}
        </article>
      `;
    })
    .join("");
})();
