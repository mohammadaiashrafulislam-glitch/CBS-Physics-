/* CBS Physics — Full Chrome Browser Web App (Offline-ready PWA)
 * Compatible 1:1 with Android FullBackupPayload JSON export/import.
 * Security: All rendered user strings are HTML-escaped; teacher passcode is SHA-256 hashed;
 * 10-minute inactivity auto-logout matches the Android app policy.
 */
(function () {
  "use strict";

  var AUTHORIZED_EMAIL = "aiashrafulislama@gmail.com";
  var TEACHER_PHONE = "01827279210";
  var FACEBOOK_URL = "https://www.facebook.com/share/1Kbp7zS5ge/";
  var STORE_KEY = "cbs_physics_web_data_v1";
  var AUTH_KEY = "cbs_physics_web_auth_v1";
  var SESSION_KEY = "cbs_physics_web_session_v1";
  var IDLE_TIMEOUT_MS = 10 * 60 * 1000; // 10 minutes
  var CLASSES_DEFAULT = [
    "৬ষ্ঠ শ্রেণি", "৭ম শ্রেণি", "৮ম শ্রেণি",
    "৯ম শ্রেণি", "১০ম শ্রেণি", "একাদশ শ্রেণি", "দ্বাদশ শ্রেণি"
  ];
  var SUBJECTS_DEFAULT = [
    "পদার্থবিজ্ঞান", "রসায়ন", "গণিত", "উচ্চতর গণিত", "জীববিজ্ঞান", "আইসিটি", "ইংরেজি", "বাংলা"
  ];
  var DAYS_BN = ["শনিবার", "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার"];
  var MONTHS_BN = [
    "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
    "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
  ];

  // ---------- Helpers ----------
  function esc(val) {
    return String(val == null ? "" : val)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function bnDigits(val) {
    var map = { "0":"০","1":"১","2":"২","3":"৩","4":"৪","5":"৫","6":"৬","7":"৭","8":"৮","9":"৯" };
    return String(val == null ? "" : val).replace(/[0-9]/g, function (d) { return map[d]; });
  }

  function asciiDigits(val) {
    var map = { "০":"0","১":"1","২":"2","৩":"3","৪":"4","৫":"5","৬":"6","৭":"7","৮":"8","৯":"9" };
    return String(val == null ? "" : val).replace(/[০-৯]/g, function (d) { return map[d]; });
  }

  function todayIso() {
    var d = new Date();
    var m = String(d.getMonth() + 1).padStart(2, "0");
    var day = String(d.getDate()).padStart(2, "0");
    return d.getFullYear() + "-" + m + "-" + day;
  }

  function fmtTaka(num) {
    var n = Number(num || 0);
    return "৳" + bnDigits(Math.round(n).toLocaleString("en-US"));
  }

  function fmtTime(ms) {
    if (!ms) return "";
    var d = new Date(ms);
    var hh = d.getHours();
    var mm = String(d.getMinutes()).padStart(2, "0");
    var ap = hh >= 12 ? "PM" : "AM";
    hh = hh % 12 || 12;
    return bnDigits(d.getDate() + "/" + (d.getMonth() + 1) + " " + hh + ":" + mm + " " + ap);
  }

  function genId() {
    return Date.now() + Math.floor(Math.random() * 1000);
  }

  function displayStudentId(id) {
    return "CBS-" + String(id || 0).slice(-4).padStart(4, "0");
  }

  function normalizePhone(raw) {
    return asciiDigits(raw || "").replace(/[^0-9]/g, "");
  }

  function waUrl(phone, text) {
    var p = normalizePhone(phone);
    if (p.length === 11 && p.startsWith("01")) p = "88" + p;
    return "https://wa.me/" + encodeURIComponent(p) + (text ? "?text=" + encodeURIComponent(text) : "");
  }

  function showToast(msg) {
    var el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(function () { el.classList.remove("show"); }, 3200);
  }

  function copyText(text, label) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(function () {
        showToast((label || "লিংক") + " কপি হয়েছে!");
      }).catch(function () {
        prompt("কপি করুন:", text);
      });
    } else {
      prompt("কপি করুন:", text);
    }
  }

  // NCTB 5.00 GPA Calculator
  function calcGrade(obtained, full) {
    var f = Number(full || 100);
    var o = Number(obtained || 0);
    var pct = f > 0 ? (o / f) * 100 : 0;
    if (pct >= 80) return { letter: "A+", gpa: 5.0, pass: true };
    if (pct >= 70) return { letter: "A", gpa: 4.0, pass: true };
    if (pct >= 60) return { letter: "A-", gpa: 3.5, pass: true };
    if (pct >= 50) return { letter: "B", gpa: 3.0, pass: true };
    if (pct >= 40) return { letter: "C", gpa: 2.0, pass: true };
    if (pct >= 33) return { letter: "D", gpa: 1.0, pass: true };
    return { letter: "F", gpa: 0.0, pass: false };
  }

  function avgGpa(results) {
    if (!results.length) return { gpa: 0, letter: "-", pass: true };
    var anyFail = false;
    var sum = 0;
    results.forEach(function (r) {
      var g = calcGrade(r.obtainedMarks, r.fullMarks);
      if (!g.pass) anyFail = true;
      sum += g.gpa;
    });
    if (anyFail) return { gpa: 0, letter: "F", pass: false };
    var gpa = sum / results.length;
    var letter = gpa >= 5 ? "A+" : gpa >= 4 ? "A" : gpa >= 3.5 ? "A-" : gpa >= 3 ? "B" : gpa >= 2 ? "C" : "D";
    return { gpa: gpa, letter: letter, pass: true };
  }

  // ---------- Storage ----------
  function defaultData() {
    return {
      app: "CBS Physics",
      students: [],
      attendance: [],
      examResults: [],
      feePayments: [],
      admissionApplications: [],
      examSchedules: [],
      classRoutines: [],
      customClasses: [],
      chats: [], // {id, studentId, displayId, studentName, className, rollNumber, phone, senderType, message, time, read}
      recycleBin: [], // {id, type, label, deletedAt, payload}
      docConfig: {
        institutionName: "CBS Physics",
        subtitle: "স্মার্ট পদার্থবিজ্ঞান ও একাডেমিক কোচিং সেন্টার",
        address: "বাংলাদেশ",
        phone: TEACHER_PHONE,
        signatoryName: "পরিচালক ও প্রধান শিক্ষক",
        signatoryTitle: "CBS Physics",
        nextSerial: 1001
      }
    };
  }

  function loadData() {
    try {
      var raw = localStorage.getItem(STORE_KEY);
      if (!raw) return defaultData();
      var parsed = JSON.parse(raw);
      return Object.assign(defaultData(), parsed);
    } catch (e) {
      return defaultData();
    }
  }

  var state = loadData();
  function saveData() {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(state));
    } catch (e) {
      showToast("ব্রাউজার স্টোরেজ পূর্ণ! ব্যাকআপ ডাউনলোড করুন।");
    }
  }

  function allClasses() {
    var set = {};
    CLASSES_DEFAULT.concat(state.customClasses || []).forEach(function (c) {
      if (c && String(c).trim()) set[String(c).trim()] = true;
    });
    return Object.keys(set);
  }

  // ---------- Auth & 10-Min Idle Auto-Logout ----------
  function getAuthStore() {
    try { return JSON.parse(localStorage.getItem(AUTH_KEY) || "null"); } catch (e) { return null; }
  }
  function saveAuthStore(obj) {
    localStorage.setItem(AUTH_KEY, JSON.stringify(obj));
  }
  function getSession() {
    try { return JSON.parse(localStorage.getItem(SESSION_KEY) || "null"); } catch (e) { return null; }
  }
  function saveSession(obj) {
    if (!obj) { localStorage.removeItem(SESSION_KEY); return; }
    obj.lastActivity = Date.now();
    localStorage.setItem(SESSION_KEY, JSON.stringify(obj));
  }

  async function hashPassword(pw, salt) {
    var text = salt + ":" + pw;
    if (window.crypto && crypto.subtle) {
      var buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
      return Array.from(new Uint8Array(buf)).map(function (b) { return b.toString(16).padStart(2, "0"); }).join("");
    }
    // Simple non-crypto fallback only for insecure file:// testing
    var h = 5381;
    for (var i = 0; i < text.length; i++) h = ((h << 5) + h) + text.charCodeAt(i);
    return "fb_" + (h >>> 0).toString(16);
  }

  var idleCheckTimer = null;
  function touchActivity() {
    var s = getSession();
    if (s) {
      s.lastActivity = Date.now();
      localStorage.setItem(SESSION_KEY, JSON.stringify(s));
    }
  }
  ["click", "keydown", "mousemove", "touchstart", "scroll"].forEach(function (evt) {
    window.addEventListener(evt, touchActivity, { passive: true });
  });

  function startIdleWatcher() {
    clearInterval(idleCheckTimer);
    idleCheckTimer = setInterval(function () {
      var s = getSession();
      if (!s) return;
      if (Date.now() - (s.lastActivity || 0) >= IDLE_TIMEOUT_MS) {
        saveSession(null);
        authNotice = "১০ মিনিট নিষ্ক্রিয় থাকায় নিরাপত্তার জন্য অটো লগআউট হয়েছে। আবার লগইন করুন।";
        showToast(authNotice);
        render();
      }
    }, 15000);
  }

  // ---------- UI State ----------
  var authTab = "teacher"; // teacher | student | admission
  var authNotice = "";
  var currentRoute = (location.hash || "#dashboard").replace(/^#/, "") || "dashboard";
  var studentFilterClass = "";
  var studentSearch = "";
  var attendanceDate = todayIso();
  var selectedExam = "";
  var feeYear = new Date().getFullYear();
  var feeMonth = new Date().getMonth() + 1;
  var admissionFilter = "ALL";
  var activeChatStudentId = null;
  var portalTab = "profile";
  var docPreviewType = "marksheet";
  var docPreviewStudentId = null;
  var docPreviewExam = "";

  // Check if session expired on initial load
  (function checkStartupExpiry() {
    var s = getSession();
    if (s && Date.now() - (s.lastActivity || 0) >= IDLE_TIMEOUT_MS) {
      saveSession(null);
      authNotice = "১০ মিনিট নিষ্ক্রিয় থাকায় নিরাপত্তার জন্য অটো লগআউট হয়েছে।";
    }
  })();

  window.addEventListener("hashchange", function () {
    var h = (location.hash || "").replace(/^#/, "");
    if (h === "admission" && !getSession()) {
      authTab = "admission";
    } else if (h) {
      currentRoute = h;
    }
    render();
  });

  function navigate(route) {
    currentRoute = route;
    if (location.hash !== "#" + route) location.hash = "#" + route;
    render();
  }

  function closeModal() {
    var m = document.getElementById("modal-root");
    if (m) m.innerHTML = "";
  }

  function openModal(html, onBind) {
    var m = document.getElementById("modal-root");
    m.innerHTML = '<div class="modal-backdrop" id="modal-bg"><div class="modal-card">' + html + '</div></div>';
    document.getElementById("modal-bg").addEventListener("click", function (e) {
      if (e.target.id === "modal-bg") closeModal();
    });
    if (typeof onBind === "function") onBind(m);
  }

  function printDoc(html) {
    var p = document.getElementById("print-root");
    p.innerHTML = html;
    window.print();
  }

  function pendingAdmissionCount() {
    return (state.admissionApplications || []).filter(function (a) { return a.status === "PENDING"; }).length;
  }

  function unreadChatCount() {
    return (state.chats || []).filter(function (c) { return c.senderType !== "teacher" && !c.read; }).length;
  }

  function studentById(id) {
    return (state.students || []).find(function (s) { return String(s.id) === String(id); }) || null;
  }

  function availableExams() {
    var set = {};
    (state.examResults || []).forEach(function (r) { if (r.examName) set[r.examName] = true; });
    (state.examSchedules || []).forEach(function (r) { if (r.title) set[r.title] = true; });
    return Object.keys(set);
  }

  function availableSubjects() {
    var set = {};
    SUBJECTS_DEFAULT.forEach(function (s) { set[s] = true; });
    (state.examResults || []).forEach(function (r) { if (r.subject) set[r.subject] = true; });
    return Object.keys(set);
  }

  function addToRecycle(type, label, payload) {
    state.recycleBin = state.recycleBin || [];
    state.recycleBin.unshift({
      id: genId(),
      type: type,
      label: label,
      deletedAt: Date.now(),
      payload: payload
    });
  }

  // ---------- Build Shareable Document HTML ----------
  function buildDocumentHtml(student, type, examName) {
    var cfg = state.docConfig || defaultData().docConfig;
    var serial = (type === "marksheet" ? "MS-" : type === "character" ? "CC-" : type === "attestation" ? "AT-" : "CT-") + (cfg.nextSerial || 1001);
    var dateBn = bnDigits(todayIso());
    var head =
      '<div class="doc-header">' +
        '<h1 style="font-size:26px;font-weight:900;color:#0f766e;">' + esc(cfg.institutionName) + '</h1>' +
        '<p style="font-size:13px;color:#334155;">' + esc(cfg.subtitle) + '</p>' +
        '<p style="font-size:12px;color:#475569;">' + esc(cfg.address) + ' • মোবাইল: ' + esc(bnDigits(cfg.phone)) + '</p>' +
        '<div class="doc-title">' +
          (type === "marksheet" ? "একাডেমিক মার্কশিট / নম্বরপত্র" :
           type === "character" ? "চারিত্রিক সনদপত্র (Character Certificate)" :
           type === "attestation" ? "প্রত্যয়ন পত্র (Attestation Letter)" :
           "কৃতিত্ব সনদপত্র (Certificate of Achievement)") +
        '</div>' +
      '</div>' +
      '<div class="flex-between text-sm mb-12">' +
        '<span>ক্রমিক নং: <strong>' + esc(serial) + '</strong></span>' +
        '<span>তারিখ: <strong>' + esc(dateBn) + '</strong></span>' +
      '</div>';

    var body = "";
    if (type === "marksheet") {
      var res = (state.examResults || []).filter(function (r) {
        return String(r.studentId) === String(student.id) && (!examName || r.examName === examName);
      });
      var sumObt = res.reduce(function (a, r) { return a + Number(r.obtainedMarks || 0); }, 0);
      var sumFull = res.reduce(function (a, r) { return a + Number(r.fullMarks || 0); }, 0);
      var g = avgGpa(res);
      var rows = res.map(function (r) {
        var gr = calcGrade(r.obtainedMarks, r.fullMarks);
        return '<tr><td>' + esc(r.subject) + '</td><td>' + bnDigits(r.fullMarks) + '</td><td><strong>' + bnDigits(r.obtainedMarks) + '</strong></td><td>' + gr.letter + '</td><td>' + bnDigits(gr.gpa.toFixed(2)) + '</td></tr>';
      }).join("") || '<tr><td colspan="5">কোনো পরীক্ষার নম্বর পাওয়া যায়নি।</td></tr>';

      body =
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:13.5px;margin-bottom:14px;">' +
          '<div>শিক্ষার্থীর নাম: <strong>' + esc(student.fullName) + '</strong></div>' +
          '<div>স্টুডেন্ট আইডি: <strong>' + esc(displayStudentId(student.id)) + '</strong></div>' +
          '<div>শ্রেণি ও শাখা: <strong>' + esc(student.className + (student.section ? " (" + student.section + ")" : "")) + '</strong></div>' +
          '<div>রোল নম্বর: <strong>' + esc(bnDigits(student.rollNumber)) + '</strong></div>' +
          '<div>অভিভাবক: <strong>' + esc(student.guardianName) + '</strong></div>' +
          '<div>পরীক্ষা: <strong>' + esc(examName || "সকল পরীক্ষা") + '</strong></div>' +
        '</div>' +
        '<table style="width:100%;border-collapse:collapse;border:1px solid #cbd5e1;font-size:13px;">' +
          '<thead><tr style="background:#f1f5f9;"><th>বিষয়</th><th>পূর্ণমান</th><th>প্রাপ্ত নম্বর</th><th>গ্রেড</th><th>জিপিএ</th></tr></thead>' +
          '<tbody>' + rows + '</tbody>' +
        '</table>' +
        '<div style="margin-top:14px;padding:12px;background:#f0fdfa;border:1px solid #99f6e4;border-radius:8px;display:flex;justify-content:space-between;font-weight:800;">' +
          '<span>মোট নম্বর: ' + bnDigits(sumObt) + ' / ' + bnDigits(sumFull) + '</span>' +
          '<span>ফলাফল: ' + (g.pass ? "উত্তীর্ণ" : "অকৃতকার্য") + '</span>' +
          '<span>জিপিএ: ' + bnDigits(g.gpa.toFixed(2)) + ' (' + g.letter + ')</span>' +
        '</div>';
    } else if (type === "character") {
      body =
        '<p style="font-size:15.5px;line-height:2;text-align:justify;margin:18px 0;">' +
        'এই মর্মে প্রত্যয়ন করা যাচ্ছে যে, <strong>' + esc(student.fullName) + '</strong>, ' +
        'অভিভাবক: <strong>' + esc(student.guardianName) + '</strong>, ' +
        'শ্রেণি: <strong>' + esc(student.className) + '</strong>, ' +
        'রোল নং: <strong>' + esc(bnDigits(student.rollNumber)) + '</strong>, ' +
        'স্টুডেন্ট আইডি: <strong>' + esc(displayStudentId(student.id)) + '</strong>, ' +
        'অত্র প্রতিষ্ঠানের একজন নিয়মিত ও মেধাবী শিক্ষার্থী। আমার জানামতে তার স্বভাব ও চরিত্র অত্যন্ত উত্তম। ' +
        'সে প্রতিষ্ঠানের সকল নিয়ম-কানুন মেনে চলে এবং রাষ্ট্র বা সমাজবিরোধী কোনো কাজে জড়িত নয়। ' +
        'আমি তার জীবনের সর্বাঙ্গীণ উন্নতি ও উজ্জ্বল ভবিষ্যৎ কামনা করি।' +
        '</p>';
    } else if (type === "attestation") {
      body =
        '<p style="font-size:15.5px;line-height:2;text-align:justify;margin:18px 0;">' +
        'এই মর্মে প্রত্যয়ন করা যাচ্ছে যে, <strong>' + esc(student.fullName) + '</strong>, ' +
        'অভিভাবক: <strong>' + esc(student.guardianName) + '</strong>, ' +
        'মোবাইল: <strong>' + esc(bnDigits(student.guardianPhone)) + '</strong>, ' +
        'বর্তমানে <strong>' + esc(cfg.institutionName) + '</strong>-এ <strong>' + esc(student.className) + '</strong> শ্রেণিতে ' +
        '(রোল: <strong>' + esc(bnDigits(student.rollNumber)) + '</strong>, আইডি: <strong>' + esc(displayStudentId(student.id)) + '</strong>) অধ্যয়নরত আছে। ' +
        'তার দাখিলকৃত তথ্য প্রতিষ্ঠানের রেজিস্টার অনুযায়ী সঠিক।' +
        '</p>';
    } else {
      var allRes = (state.examResults || []).filter(function (r) { return String(r.studentId) === String(student.id); });
      var ag = avgGpa(allRes);
      body =
        '<div style="text-align:center;margin:20px 0;">' +
        '<p style="font-size:15px;color:#475569;">অসাধারণ একাডেমিক পারফরম্যান্স ও নিষ্ঠার স্বীকৃতিস্বরূপ প্রদান করা হলো</p>' +
        '<h2 style="font-size:28px;font-weight:900;color:#0f172a;margin:14px 0 8px;">' + esc(student.fullName) + '</h2>' +
        '<p style="font-size:15px;color:#334155;">' + esc(student.className) + ' • রোল ' + esc(bnDigits(student.rollNumber)) + ' • আইডি ' + esc(displayStudentId(student.id)) + '</p>' +
        (allRes.length ? '<p style="font-size:16px;font-weight:800;color:#0f766e;margin-top:10px;">অর্জিত গড় জিপিএ: ' + bnDigits(ag.gpa.toFixed(2)) + ' (' + ag.letter + ')</p>' : '') +
        '<p style="font-size:14.5px;margin-top:12px;">তার উজ্জ্বল ভবিষ্যৎ ও উত্তরোত্তর সাফল্য কামনা করি।</p>' +
        '</div>';
    }

    return '<div class="doc-sheet">' + head + body +
      '<div class="doc-sig">' +
        '<div>তারিখ ও সিল</div>' +
        '<div><strong>' + esc(cfg.signatoryName) + '</strong><br/>' + esc(cfg.signatoryTitle) + '</div>' +
      '</div></div>';
  }

  // ---------- Auth Screen ----------
  function renderAuthScreen() {
    var hasTeacherPw = !!getAuthStore();
    var body = "";
    if (authTab === "teacher") {
      body =
        '<form id="teacher-auth-form" style="display:grid;gap:12px;">' +
          '<div class="notice">' +
            (hasTeacherPw
              ? 'শুধুমাত্র অনুমোদিত শিক্ষক অ্যাকাউন্ট (<strong>' + esc(AUTHORIZED_EMAIL) + '</strong>) দিয়ে প্রবেশ করা যাবে।'
              : 'প্রথমবার ব্যবহারের জন্য শিক্ষক পাসকোড সেট করুন (কমপক্ষে ৬ অক্ষর)। এটি শুধু আপনার ব্রাউজারে নিরাপদ হ্যাশ হিসেবে সংরক্ষিত থাকবে।') +
          '</div>' +
          '<label class="field">শিক্ষক জিমেইল<input type="email" id="t-email" value="' + esc(AUTHORIZED_EMAIL) + '" required /></label>' +
          '<label class="field">পাসকোড / পাসওয়ার্ড<input type="password" id="t-pw" minlength="6" required placeholder="কমপক্ষে ৬ অক্ষর" /></label>' +
          (hasTeacherPw ? '' : '<label class="field">পাসওয়ার্ড নিশ্চিত করুন<input type="password" id="t-pw2" minlength="6" required /></label>') +
          '<button class="btn btn-primary w-full" type="submit">' + (hasTeacherPw ? 'শিক্ষক প্যানেলে লগইন' : 'অ্যাকাউন্ট সেটআপ ও প্রবেশ') + '</button>' +
        '</form>';
    } else if (authTab === "student") {
      body =
        '<form id="student-auth-form" style="display:grid;gap:12px;">' +
          '<div class="notice">আপনার নিবন্ধিত মোবাইল নম্বর ও রোল নম্বর দিয়ে শুধু নিজের তথ্য, ফলাফল, হাজিরা ও শিক্ষকের সাথে চ্যাট দেখুন।</div>' +
          '<label class="field">অভিভাবক/শিক্ষার্থীর মোবাইল নম্বর<input type="tel" id="s-phone" required placeholder="01XXXXXXXXX" /></label>' +
          '<label class="field">রোল নম্বর<input type="text" id="s-roll" required placeholder="যেমন: 1 বা ১" /></label>' +
          '<button class="btn btn-blue w-full" type="submit">আমার পোর্টাল খুলুন</button>' +
        '</form>';
    } else {
      body =
        '<form id="public-admission-form" style="display:grid;gap:10px;">' +
          '<div class="notice notice-ok">নতুন শিক্ষার্থীর সকল তথ্য দিয়ে ফর্ম জমা দিন — শিক্ষকের <strong>ভর্তি অনুমোদন</strong> পাতায় চলে যাবে।</div>' +
          '<label class="field">শিক্ষার্থীর পূর্ণ নাম *<input id="pa-name" required /></label>' +
          '<div class="form-grid">' +
            '<label class="field">শ্রেণি *<select id="pa-class">' + allClasses().map(function (c) { return '<option>' + esc(c) + '</option>'; }).join("") + '</select></label>' +
            '<label class="field">শাখা<input id="pa-sec" placeholder="A / B" /></label>' +
          '</div>' +
          '<div class="form-grid">' +
            '<label class="field">লিঙ্গ<select id="pa-gender"><option>ছাত্র</option><option>ছাত্রী</option></select></label>' +
            '<label class="field">রক্তের গ্রুপ<input id="pa-blood" placeholder="A+, O+" /></label>' +
          '</div>' +
          '<label class="field">অভিভাবকের নাম *<input id="pa-gname" required /></label>' +
          '<label class="field">অভিভাবকের মোবাইল *<input id="pa-gphone" type="tel" required placeholder="01XXXXXXXXX" /></label>' +
          '<label class="field">জন্ম তারিখ<input id="pa-dob" type="date" /></label>' +
          '<label class="field">পূর্ববর্তী স্কুল<input id="pa-school" /></label>' +
          '<label class="field">ঠিকানা<input id="pa-addr" /></label>' +
          '<label class="field">নোট / মন্তব্য<textarea id="pa-notes"></textarea></label>' +
          '<button class="btn btn-green w-full" type="submit">ভর্তি আবেদন জমা দিন</button>' +
        '</form>';
    }

    document.getElementById("app").innerHTML =
      '<div class="auth-wrap"><div class="auth-card">' +
        '<div class="auth-brand">' +
          '<img src="./assets/cbs-physics-icon.png" alt="CBS Physics" />' +
          '<h1 class="brand-gradient" style="font-size:28px;">CBS Physics</h1>' +
          '<p class="text-sm text-muted">Chrome ওয়েব অ্যাপ • ১০ মিনিট নিষ্ক্রিয়তায় অটো লগআউট</p>' +
        '</div>' +
        (authNotice ? '<div class="notice notice-warn mb-12">' + esc(authNotice) + '</div>' : '') +
        '<div class="segmented">' +
          '<button type="button" data-atab="teacher" class="' + (authTab === "teacher" ? "active" : "") + '">শিক্ষক</button>' +
          '<button type="button" data-atab="student" class="' + (authTab === "student" ? "active" : "") + '">শিক্ষার্থী</button>' +
          '<button type="button" data-atab="admission" class="' + (authTab === "admission" ? "active" : "") + '">অনলাইন ভর্তি</button>' +
        '</div>' +
        body +
        '<div class="flex-between mt-16 text-xs text-muted">' +
          '<a href="./index.html" style="color:var(--blue);text-decoration:none;font-weight:700;">← APK ডাউনলোড পেজ</a>' +
          '<a href="' + esc(FACEBOOK_URL) + '" target="_blank" rel="noopener" style="color:var(--blue);text-decoration:none;font-weight:700;">ফেসবুক পেজ</a>' +
        '</div>' +
      '</div></div>';

    document.querySelectorAll("[data-atab]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        authTab = btn.getAttribute("data-atab");
        authNotice = "";
        render();
      });
    });

    var tForm = document.getElementById("teacher-auth-form");
    if (tForm) {
      tForm.addEventListener("submit", async function (e) {
        e.preventDefault();
        var email = document.getElementById("t-email").value.trim().toLowerCase();
        var pw = document.getElementById("t-pw").value;
        if (email !== AUTHORIZED_EMAIL.toLowerCase()) {
          authNotice = "শুধুমাত্র অনুমোদিত শিক্ষক জিমেইল (" + AUTHORIZED_EMAIL + ") ব্যবহার করা যাবে।";
          render();
          return;
        }
        var stored = getAuthStore();
        if (!stored) {
          var pw2 = document.getElementById("t-pw2").value;
          if (pw.length < 6 || pw !== pw2) {
            authNotice = "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে এবং দুইবার একই দিতে হবে।";
            render();
            return;
          }
          var salt = String(Date.now()) + "_" + Math.random().toString(36).slice(2);
          var hash = await hashPassword(pw, salt);
          saveAuthStore({ email: email, salt: salt, hash: hash });
        } else {
          var check = await hashPassword(pw, stored.salt);
          if (check !== stored.hash) {
            authNotice = "পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।";
            render();
            return;
          }
        }
        authNotice = "";
        saveSession({ role: "teacher", email: email });
        currentRoute = "dashboard";
        startIdleWatcher();
        render();
      });
    }

    var sForm = document.getElementById("student-auth-form");
    if (sForm) {
      sForm.addEventListener("submit", function (e) {
        e.preventDefault();
        var phone = normalizePhone(document.getElementById("s-phone").value);
        var roll = asciiDigits(document.getElementById("s-roll").value).trim();
        var match = (state.students || []).find(function (st) {
          return normalizePhone(st.guardianPhone).endsWith(phone.slice(-10)) &&
            phone.length >= 10 &&
            asciiDigits(st.rollNumber).trim() === roll;
        });
        if (!match) {
          authNotice = "এই মোবাইল ও রোল নম্বরে কোনো শিক্ষার্থী পাওয়া যায়নি। শিক্ষকের কাছ থেকে ব্যাকআপ ইমপোর্ট করা আছে কিনা নিশ্চিত করুন।";
          render();
          return;
        }
        authNotice = "";
        saveSession({ role: "student", studentId: match.id });
        portalTab = "profile";
        startIdleWatcher();
        render();
      });
    }

    var paForm = document.getElementById("public-admission-form");
    if (paForm) {
      paForm.addEventListener("submit", function (e) {
        e.preventDefault();
        var code = "ADM-" + String(Date.now()).slice(-6);
        var app = {
          id: genId(),
          applicationCode: code,
          fullName: document.getElementById("pa-name").value.trim(),
          className: document.getElementById("pa-class").value,
          section: document.getElementById("pa-sec").value.trim(),
          gender: document.getElementById("pa-gender").value,
          bloodGroup: document.getElementById("pa-blood").value.trim(),
          guardianName: document.getElementById("pa-gname").value.trim(),
          guardianPhone: document.getElementById("pa-gphone").value.trim(),
          dateOfBirth: document.getElementById("pa-dob").value,
          previousSchool: document.getElementById("pa-school").value.trim(),
          address: document.getElementById("pa-addr").value.trim(),
          notes: document.getElementById("pa-notes").value.trim(),
          status: "PENDING",
          submittedAt: Date.now()
        };
        state.admissionApplications = state.admissionApplications || [];
        state.admissionApplications.unshift(app);
        saveData();
        authNotice = "আবেদন সফলভাবে জমা হয়েছে! আবেদন আইডি: " + code;
        showToast("ভর্তি আবেদন জমা হয়েছে!");
        render();
      });
    }
  }

  // ---------- Student Portal ----------
  function renderStudentPortal(session) {
    var st = studentById(session.studentId);
    if (!st) {
      saveSession(null);
      render();
      return;
    }
    var myAtt = (state.attendance || []).filter(function (a) { return String(a.studentId) === String(st.id); });
    var myRes = (state.examResults || []).filter(function (r) { return String(r.studentId) === String(st.id); });
    var myPay = (state.feePayments || []).filter(function (p) { return String(p.studentId) === String(st.id); });
    var myRt = (state.classRoutines || []).filter(function (r) { return !r.className || r.className === st.className; });
    var myChats = (state.chats || []).filter(function (c) { return String(c.studentId) === String(st.id); })
      .sort(function (a, b) { return a.time - b.time; });
    var g = avgGpa(myRes);
    var presentPct = myAtt.length ? Math.round((myAtt.filter(function (a) { return a.status === "PRESENT" || a.status === "LATE"; }).length / myAtt.length) * 100) : 0;

    var tabHtml = "";
    if (portalTab === "profile") {
      tabHtml =
        '<div class="hero-banner mb-16">' +
          '<div class="pill" style="background:rgba(255,255,255,0.2);color:#fff;">ID: ' + esc(displayStudentId(st.id)) + '</div>' +
          '<h2 style="font-size:24px;margin-top:6px;">' + esc(st.fullName) + '</h2>' +
          '<p style="opacity:0.9;">' + esc(st.className) + (st.section ? " (" + esc(st.section) + ")" : "") + ' • রোল ' + bnDigits(st.rollNumber) + '</p>' +
        '</div>' +
        '<div class="kpi-grid mb-16">' +
          '<div class="kpi-card"><div class="kpi-label">উপস্থিতির হার</div><div class="kpi-value">' + bnDigits(presentPct) + '%</div></div>' +
          '<div class="kpi-card"><div class="kpi-label">গড় জিপিএ</div><div class="kpi-value">' + (myRes.length ? bnDigits(g.gpa.toFixed(2)) + ' (' + g.letter + ')' : '-') + '</div></div>' +
          '<div class="kpi-card"><div class="kpi-label">মাসিক বেতন</div><div class="kpi-value">' + fmtTaka(st.monthlyFee) + '</div></div>' +
        '</div>' +
        '<div class="card">' +
          '<h3 class="mb-8">ব্যক্তিগত তথ্য</h3>' +
          '<p class="text-sm">অভিভাবক: <strong>' + esc(st.guardianName) + '</strong> (' + esc(bnDigits(st.guardianPhone)) + ')</p>' +
          (st.bloodGroup ? '<p class="text-sm mt-8">রক্তের গ্রুপ: <strong>' + esc(st.bloodGroup) + '</strong></p>' : '') +
          (st.address ? '<p class="text-sm mt-8">ঠিকানা: <strong>' + esc(st.address) + '</strong></p>' : '') +
          '<div class="flex flex-wrap gap-8 mt-12">' +
            '<a class="btn btn-primary btn-sm" href="tel:' + esc(TEACHER_PHONE) + '">শিক্ষককে কল</a>' +
            '<a class="btn btn-green btn-sm" href="' + esc(waUrl(TEACHER_PHONE, "আসসালামু আলাইকুম, আমি " + st.fullName)) + '" target="_blank" rel="noopener">WhatsApp</a>' +
            '<button class="btn btn-violet btn-sm" id="portal-open-chat">শিক্ষকের সাথে চ্যাট</button>' +
          '</div>' +
        '</div>';
    } else if (portalTab === "results") {
      var grouped = {};
      myRes.forEach(function (r) {
        grouped[r.examName] = grouped[r.examName] || [];
        grouped[r.examName].push(r);
      });
      var keys = Object.keys(grouped);
      tabHtml = keys.length ? keys.map(function (ex) {
        var list = grouped[ex];
        var exG = avgGpa(list);
        return '<div class="card">' +
          '<div class="flex-between mb-8"><h3>' + esc(ex) + '</h3>' +
            '<div class="flex gap-8"><span class="pill ' + (exG.pass ? "pill-green" : "pill-red") + '">GPA ' + bnDigits(exG.gpa.toFixed(2)) + ' (' + exG.letter + ')</span>' +
            '<button class="btn btn-outline btn-sm" data-print-ex="' + esc(ex) + '">প্রিন্ট / PDF</button></div></div>' +
          '<div class="table-wrap"><table><thead><tr><th>বিষয়</th><th>প্রাপ্ত</th><th>পূর্ণমান</th><th>গ্রেড</th></tr></thead><tbody>' +
          list.map(function (r) {
            var gr = calcGrade(r.obtainedMarks, r.fullMarks);
            return '<tr><td>' + esc(r.subject) + '</td><td><strong>' + bnDigits(r.obtainedMarks) + '</strong></td><td>' + bnDigits(r.fullMarks) + '</td><td>' + gr.letter + '</td></tr>';
          }).join("") + '</tbody></table></div></div>';
      }).join("") : '<div class="card"><p class="text-muted">এখনও কোনো ফলাফল প্রকাশিত হয়নি।</p></div>';
    } else if (portalTab === "attendance") {
      tabHtml = '<div class="card"><h3 class="mb-8">উপস্থিতির তালিকা</h3>' +
        (myAtt.length ? '<div class="table-wrap"><table><thead><tr><th>তারিখ</th><th>অবস্থা</th><th>নোট</th></tr></thead><tbody>' +
          myAtt.slice().sort(function (a, b) { return b.date.localeCompare(a.date); }).map(function (a) {
            var label = a.status === "PRESENT" ? "উপস্থিত" : a.status === "ABSENT" ? "অনুপস্থিত" : a.status === "LATE" ? "বিলম্ব" : "ছুটি";
            var cls = a.status === "PRESENT" ? "pill-green" : a.status === "ABSENT" ? "pill-red" : "pill-amber";
            return '<tr><td>' + bnDigits(a.date) + '</td><td><span class="pill ' + cls + '">' + label + '</span></td><td>' + esc(a.note || "") + '</td></tr>';
          }).join("") + '</tbody></table></div>' : '<p class="text-muted">কোনো হাজিরার তথ্য নেই।</p>') + '</div>';
    } else if (portalTab === "fees") {
      tabHtml = '<div class="card"><h3 class="mb-8">বেতন পরিশোধের ইতিহাস</h3>' +
        (myPay.length ? '<div class="table-wrap"><table><thead><tr><th>মাস</th><th>পরিমাণ</th><th>তারিখ</th></tr></thead><tbody>' +
          myPay.map(function (p) {
            return '<tr><td>' + esc(MONTHS_BN[(p.month || 1) - 1] || p.month) + ' ' + bnDigits(p.year) + '</td><td><strong>' + fmtTaka(p.amountPaid) + '</strong></td><td>' + bnDigits(p.paymentDate) + '</td></tr>';
          }).join("") + '</tbody></table></div>' : '<p class="text-muted">এখনও কোনো বেতন রেকর্ড নেই।</p>') + '</div>';
    } else if (portalTab === "chat") {
      tabHtml =
        '<div class="chat-window">' +
          '<div class="flex-between" style="padding:12px 14px;border-bottom:1px solid var(--border);">' +
            '<div><strong>শিক্ষকের সাথে ব্যক্তিগত চ্যাট</strong><div class="text-xs text-muted">শুধু আপনি ও শিক্ষক দেখতে পারবেন</div></div>' +
            '<a class="btn btn-green btn-sm" href="' + esc(waUrl(TEACHER_PHONE, "আসসালামু আলাইকুম, আমি " + st.fullName)) + '" target="_blank" rel="noopener">WhatsApp</a>' +
          '</div>' +
          '<div class="chat-messages" id="portal-chat-msgs">' +
            (myChats.length ? myChats.map(function (m) {
              var me = m.senderType !== "teacher";
              return '<div class="bubble-row ' + (me ? "me" : "them") + '"><div class="bubble ' + (me ? "me" : "them") + '">' +
                esc(m.message) + '<div class="bubble-meta">' + (me ? "আপনি" : "শিক্ষক") + ' • ' + fmtTime(m.time) + '</div></div></div>';
            }).join("") : '<p class="text-muted text-sm" style="text-align:center;margin-top:24px;">প্রথম বার্তা পাঠিয়ে শিক্ষকের সাথে কথা শুরু করুন।</p>') +
          '</div>' +
          '<form class="chat-composer" id="portal-chat-form">' +
            '<input id="portal-chat-input" placeholder="বার্তা লিখুন..." required />' +
            '<button class="btn btn-primary" type="submit">পাঠান</button>' +
          '</form>' +
        '</div>';
    } else {
      tabHtml = '<div class="card"><h3 class="mb-8">ক্লাস রুটিন</h3>' +
        (myRt.length ? myRt.map(function (r) {
          return '<p class="text-sm mb-8"><strong>' + esc(DAYS_BN[r.dayOfWeek] || "") + '</strong> • ' + esc(r.startTime) + ' — ' + esc(r.subject) + '</p>';
        }).join("") : '<p class="text-muted">কোনো রুটিন যুক্ত করা হয়নি।</p>') + '</div>';
    }

    document.getElementById("app").innerHTML =
      '<div class="main-col" style="padding-bottom:74px;">' +
        '<header class="topbar">' +
          '<div><div class="page-title">' + esc(st.fullName) + '</div><div class="page-subtitle">শিক্ষার্থী পোর্টাল • ' + esc(displayStudentId(st.id)) + '</div></div>' +
          '<div class="flex gap-8">' +
            '<button class="btn btn-soft btn-sm" id="portal-chat-top">চ্যাট</button>' +
            '<button class="btn btn-outline btn-sm" id="portal-logout">লগআউট</button>' +
          '</div>' +
        '</header>' +
        '<main class="content">' +
          '<div class="chip-row mb-16">' +
            [["profile","প্রোফাইল"],["results","ফলাফল"],["attendance","হাজিরা"],["fees","বেতন"],["routine","রুটিন"],["chat","চ্যাট"]].map(function (t) {
              return '<button class="chip-btn ' + (portalTab === t[0] ? "active" : "") + '" data-ptab="' + t[0] + '">' + t[1] + '</button>';
            }).join("") +
          '</div>' +
          tabHtml +
        '</main>' +
      '</div>';

    document.querySelectorAll("[data-ptab]").forEach(function (b) {
      b.addEventListener("click", function () { portalTab = b.getAttribute("data-ptab"); render(); });
    });
    document.getElementById("portal-logout").addEventListener("click", function () { saveSession(null); render(); });
    document.getElementById("portal-chat-top").addEventListener("click", function () { portalTab = "chat"; render(); });
    var openChatBtn = document.getElementById("portal-open-chat");
    if (openChatBtn) openChatBtn.addEventListener("click", function () { portalTab = "chat"; render(); });
    document.querySelectorAll("[data-print-ex]").forEach(function (b) {
      b.addEventListener("click", function () {
        printDoc(buildDocumentHtml(st, "marksheet", b.getAttribute("data-print-ex")));
      });
    });
    var cForm = document.getElementById("portal-chat-form");
    if (cForm) {
      var msgsEl = document.getElementById("portal-chat-msgs");
      if (msgsEl) msgsEl.scrollTop = msgsEl.scrollHeight;
      cForm.addEventListener("submit", function (e) {
        e.preventDefault();
        var txt = document.getElementById("portal-chat-input").value.trim();
        if (!txt) return;
        state.chats = state.chats || [];
        state.chats.push({
          id: genId(),
          studentId: st.id,
          displayId: displayStudentId(st.id),
          studentName: st.fullName,
          className: st.className,
          rollNumber: st.rollNumber,
          phone: st.guardianPhone,
          senderType: "student",
          message: txt,
          time: Date.now(),
          read: false
        });
        saveData();
        render();
      });
    }
  }

  // ---------- Teacher App Shell ----------
  var NAV_ITEMS = [
    { id: "dashboard", label: "ড্যাশবোর্ড", icon: "🏠" },
    { id: "students", label: "শিক্ষার্থী", icon: "👥" },
    { id: "attendance", label: "উপস্থিতি", icon: "✅" },
    { id: "results", label: "ফলাফল ও মেধা", icon: "🏆" },
    { id: "data-entry", label: "ডাটা এন্ট্রি / CSV", icon: "📊" },
    { id: "documents", label: "মার্কশিট ও সনদ", icon: "🎓" },
    { id: "fees", label: "মাসিক বেতন", icon: "💰" },
    { id: "admission-review", label: "ভর্তি অনুমোদন", icon: "📝", badge: "adm" },
    { id: "chat", label: "শিক্ষার্থী চ্যাট", icon: "💬", badge: "chat" },
    { id: "routine", label: "রুটিন ও পরীক্ষা", icon: "📅" },
    { id: "recycle", label: "রিসাইকেল বিন", icon: "🗑️" },
    { id: "backup", label: "ব্যাকআপ ও লিংক", icon: "☁️" }
  ];

  function renderTeacherApp() {
    var pendAdm = pendingAdmissionCount();
    var unread = unreadChatCount();
    var activeNav = NAV_ITEMS.find(function (n) { return n.id === currentRoute; }) || NAV_ITEMS[0];

    var pageHtml = "";
    if (currentRoute === "students") pageHtml = viewStudents();
    else if (currentRoute === "attendance") pageHtml = viewAttendance();
    else if (currentRoute === "results" || currentRoute === "merit") pageHtml = viewResults();
    else if (currentRoute === "data-entry") pageHtml = viewDataEntry();
    else if (currentRoute === "documents") pageHtml = viewDocuments();
    else if (currentRoute === "fees") pageHtml = viewFees();
    else if (currentRoute === "admission-review") pageHtml = viewAdmissions();
    else if (currentRoute === "chat") pageHtml = viewChat();
    else if (currentRoute === "routine") pageHtml = viewRoutine();
    else if (currentRoute === "recycle") pageHtml = viewRecycle();
    else if (currentRoute === "backup") pageHtml = viewBackup();
    else pageHtml = viewDashboard();

    var sidebarHtml =
      '<aside class="sidebar">' +
        '<div class="sidebar-brand">' +
          '<img src="./assets/cbs-physics-icon.png" alt="CBS Physics" />' +
          '<div><div class="brand-gradient" style="font-size:18px;">CBS Physics</div><div class="text-xs text-muted">ওয়েব পোর্টাল (Chrome)</div></div>' +
        '</div>' +
        NAV_ITEMS.map(function (n) {
          var b = n.badge === "adm" && pendAdm > 0 ? pendAdm : n.badge === "chat" && unread > 0 ? unread : 0;
          return '<button class="nav-item ' + (activeNav.id === n.id ? "active" : "") + '" data-nav="' + n.id + '">' +
            '<span>' + n.icon + '</span><span>' + n.label + '</span>' +
            (b > 0 ? '<span class="nav-badge">' + bnDigits(b) + '</span>' : '') +
          '</button>';
        }).join("") +
        '<div style="margin-top:auto;padding-top:12px;border-top:1px solid var(--border);">' +
          '<button class="nav-item" id="btn-logout" style="color:var(--rose);"><span>🔒</span><span>লগআউট</span></button>' +
        '</div>' +
      '</aside>';

    document.getElementById("app").innerHTML =
      '<div class="shell">' +
        sidebarHtml +
        '<div class="main-col">' +
          '<header class="topbar">' +
            '<div><div class="page-title">' + activeNav.icon + ' ' + activeNav.label + '</div><div class="page-subtitle">CBS Physics • ১০ মিনিট নিষ্ক্রিয়তায় অটো লগআউট</div></div>' +
            '<div class="flex gap-8">' +
              '<button class="btn btn-soft btn-sm" data-nav="backup">ব্যাকআপ</button>' +
              '<button class="btn btn-outline btn-sm" id="btn-logout-top">লগআউট</button>' +
            '</div>' +
          '</header>' +
          '<main class="content">' + pageHtml + '</main>' +
        '</div>' +
        '<nav class="bottom-nav">' +
          [["dashboard","হোম","🏠"],["students","শিক্ষার্থী","👥"],["results","ফলাফল","🏆"],["chat","চ্যাট","💬"],["admission-review","ভর্তি","📝"]].map(function (b) {
            return '<button class="' + (activeNav.id === b[0] ? "active" : "") + '" data-nav="' + b[0] + '"><span style="font-size:17px;">' + b[2] + '</span><span>' + b[1] + '</span></button>';
          }).join("") +
        '</nav>' +
      '</div>';

    document.querySelectorAll("[data-nav]").forEach(function (el) {
      el.addEventListener("click", function () { navigate(el.getAttribute("data-nav")); });
    });
    ["btn-logout", "btn-logout-top"].forEach(function (id) {
      var el = document.getElementById(id);
      if (el) el.addEventListener("click", function () { saveSession(null); authNotice = ""; render(); });
    });

    bindCurrentView();
  }

  // ---------- Views ----------
  function viewDashboard() {
    var tIso = todayIso();
    var todayAtt = (state.attendance || []).filter(function (a) { return a.date === tIso; });
    var presentToday = todayAtt.filter(function (a) { return a.status === "PRESENT" || a.status === "LATE"; }).length;
    var monthPay = (state.feePayments || []).filter(function (p) { return p.year === feeYear && p.month === feeMonth; });
    var collected = monthPay.reduce(function (a, p) { return a + Number(p.amountPaid || 0); }, 0);
    var expected = (state.students || []).reduce(function (a, s) { return a + Number(s.monthlyFee || 0); }, 0);
    var due = Math.max(0, expected - collected);

    return (
      '<div class="hero-banner mb-16">' +
        '<div class="flex-between flex-wrap gap-10">' +
          '<div><h2 style="font-size:23px;">আসসালামু আলাইকুম! 👋</h2><p style="opacity:0.92;font-size:14px;">' + bnDigits(tIso) + ' • মোট ' + bnDigits(state.students.length) + ' জন শিক্ষার্থী</p></div>' +
          '<button class="btn" style="background:#fff;color:#0f766e;" data-nav="backup">Android ব্যাকআপ ইমপোর্ট</button>' +
        '</div>' +
      '</div>' +
      '<div class="kpi-grid mb-16">' +
        '<div class="kpi-card" data-nav="students"><div class="kpi-label">মোট শিক্ষার্থী</div><div class="kpi-value" style="color:var(--blue);">' + bnDigits(state.students.length) + ' জন</div></div>' +
        '<div class="kpi-card" data-nav="attendance"><div class="kpi-label">আজকের উপস্থিতি</div><div class="kpi-value" style="color:var(--green);">' + bnDigits(presentToday) + ' জন</div></div>' +
        '<div class="kpi-card" data-nav="fees"><div class="kpi-label">চলতি মাসের আদায়</div><div class="kpi-value" style="color:var(--violet);">' + fmtTaka(collected) + '</div></div>' +
        '<div class="kpi-card" data-nav="fees"><div class="kpi-label">মোট বকেয়া</div><div class="kpi-value" style="color:var(--orange);">' + fmtTaka(due) + '</div></div>' +
      '</div>' +
      '<h3 class="mb-12">প্রতিটি আইকনের আলাদা আলাদা কাজ</h3>' +
      '<div class="hub-grid">' +
        hubTile("chat", "💬", "শিক্ষার্থী চ্যাট", unreadChatCount() > 0 ? bnDigits(unreadChatCount()) + "টি নতুন বার্তা" : "সরাসরি কথোপকথন") +
        hubTile("admission-review", "📝", "ভর্তি অনুমোদন", pendingAdmissionCount() > 0 ? bnDigits(pendingAdmissionCount()) + "টি অপেক্ষমাণ" : "সকল আবেদন দেখুন") +
        hubTile("data-entry", "📊", "ডাটা এন্ট্রি / CSV", "সব শিক্ষার্থীর মার্ক একবারে") +
        hubTile("results", "🏆", "ফলাফল ও মেধা তালিকা", "NCTB 5.00 GPA র‍্যাঙ্কিং") +
        hubTile("documents", "🎓", "মার্কশিট ও সনদপত্র", "প্রিন্ট ও PDF ডাউনলোড") +
        hubTile("routine", "📅", "ক্লাস রুটিন ও পরীক্ষা", "সাপ্তাহিক সময়সূচি") +
        hubTile("recycle", "🗑️", "রিসাইকেল বিন", bnDigits((state.recycleBin || []).length) + "টি মুছে ফেলা তথ্য") +
        hubTile("backup", "☁️", "ব্যাকআপ ও WWW লিংক", "JSON রপ্তানি ও লিংক শেয়ার") +
      '</div>'
    );
  }

  function hubTile(route, icon, title, sub) {
    return '<button class="hub-tile" data-nav="' + route + '">' +
      '<span class="hub-icon" style="background:var(--primary-soft);">' + icon + '</span>' +
      '<div class="hub-title">' + title + '</div>' +
      '<div class="hub-sub">' + sub + '</div>' +
    '</button>';
  }

  function viewStudents() {
    var list = (state.students || []).filter(function (s) {
      var okC = !studentFilterClass || s.className === studentFilterClass;
      var q = studentSearch.toLowerCase();
      var okQ = !q || (s.fullName || "").toLowerCase().includes(q) || String(s.rollNumber || "").includes(q) || String(s.guardianPhone || "").includes(q);
      return okC && okQ;
    });

    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<div class="flex flex-wrap gap-8" style="flex:1;min-width:220px;">' +
          '<input id="st-search" placeholder="নাম, রোল বা মোবাইল খুঁজুন..." value="' + esc(studentSearch) + '" style="max-width:260px;" />' +
          '<select id="st-filter-class" style="max-width:180px;"><option value="">সকল শ্রেণি</option>' +
            allClasses().map(function (c) { return '<option ' + (studentFilterClass === c ? "selected" : "") + '>' + esc(c) + '</option>'; }).join("") +
          '</select>' +
        '</div>' +
        '<button class="btn btn-primary" id="btn-add-student">+ নতুন শিক্ষার্থী</button>' +
      '</div>' +
      '<div class="table-wrap"><table><thead><tr><th>আইডি</th><th>নাম</th><th>শ্রেণি ও রোল</th><th>মোবাইল</th><th>বেতন</th><th>কাজ</th></tr></thead><tbody>' +
      (list.length ? list.map(function (s) {
        return '<tr>' +
          '<td class="mono">' + esc(displayStudentId(s.id)) + '</td>' +
          '<td><strong>' + esc(s.fullName) + '</strong><div class="text-xs text-muted">' + esc(s.guardianName) + '</div></td>' +
          '<td>' + esc(s.className) + (s.section ? " (" + esc(s.section) + ")" : "") + ' • রোল ' + bnDigits(s.rollNumber) + '</td>' +
          '<td>' + esc(bnDigits(s.guardianPhone)) + '</td>' +
          '<td>' + fmtTaka(s.monthlyFee) + '</td>' +
          '<td><div class="flex gap-6">' +
            '<button class="btn btn-soft btn-sm" data-doc-st="' + s.id + '">সনদ</button>' +
            '<button class="btn btn-outline btn-sm" data-edit-st="' + s.id + '">এডিট</button>' +
            '<button class="btn btn-danger btn-sm" data-del-st="' + s.id + '">মুছুন</button>' +
          '</div></td>' +
        '</tr>';
      }).join("") : '<tr><td colspan="6" class="text-muted">কোনো শিক্ষার্থী নেই। "+ নতুন শিক্ষার্থী" বাটনে ক্লিক করুন বা ব্যাকআপ ইমপোর্ট করুন।</td></tr>') +
      '</tbody></table></div></div>';
  }

  function viewAttendance() {
    var map = {};
    (state.attendance || []).forEach(function (a) {
      if (a.date === attendanceDate) map[a.studentId] = a.status;
    });
    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<div class="flex gap-8"><label class="field">তারিখ<input type="date" id="att-date" value="' + esc(attendanceDate) + '" /></label></div>' +
        '<button class="btn btn-green" id="btn-all-present">সবাইকে উপস্থিত করুন</button>' +
      '</div>' +
      '<div class="table-wrap"><table><thead><tr><th>রোল</th><th>শিক্ষার্থী</th><th>শ্রেণি</th><th>অবস্থা</th></tr></thead><tbody>' +
      ((state.students || []).length ? state.students.map(function (s) {
        var cur = map[s.id] || "";
        return '<tr><td>' + bnDigits(s.rollNumber) + '</td><td><strong>' + esc(s.fullName) + '</strong></td><td>' + esc(s.className) + '</td><td><div class="flex flex-wrap gap-6">' +
          [["PRESENT","উপস্থিত","btn-green"],["ABSENT","অনুপস্থিত","btn-danger"],["LATE","বিলম্ব","btn-soft"],["EXCUSED","ছুটি","btn-outline"]].map(function (opt) {
            return '<button class="btn btn-sm ' + (cur === opt[0] ? opt[2] : "btn-outline") + '" data-att-st="' + s.id + '" data-att-val="' + opt[0] + '">' + opt[1] + '</button>';
          }).join("") + '</div></td></tr>';
      }).join("") : '<tr><td colspan="4" class="text-muted">আগে শিক্ষার্থী যুক্ত করুন।</td></tr>') +
      '</tbody></table></div></div>';
  }

  function viewResults() {
    var exams = availableExams();
    if (!selectedExam && exams.length) selectedExam = exams[0];
    var filtered = (state.examResults || []).filter(function (r) { return !selectedExam || r.examName === selectedExam; });
    var byStudent = {};
    filtered.forEach(function (r) {
      byStudent[r.studentId] = byStudent[r.studentId] || [];
      byStudent[r.studentId].push(r);
    });
    var ranked = Object.keys(byStudent).map(function (sid) {
      var st = studentById(sid);
      if (!st) return null;
      var list = byStudent[sid];
      var obt = list.reduce(function (a, r) { return a + Number(r.obtainedMarks || 0); }, 0);
      var full = list.reduce(function (a, r) { return a + Number(r.fullMarks || 0); }, 0);
      return { st: st, list: list, obt: obt, full: full, g: avgGpa(list) };
    }).filter(Boolean).sort(function (a, b) {
      if (b.g.gpa !== a.g.gpa) return b.g.gpa - a.g.gpa;
      return b.obt - a.obt;
    });

    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<select id="res-exam-filter" style="max-width:260px;"><option value="">সকল পরীক্ষা</option>' +
          exams.map(function (e) { return '<option ' + (selectedExam === e ? "selected" : "") + '>' + esc(e) + '</option>'; }).join("") +
        '</select>' +
        '<div class="flex gap-8"><button class="btn btn-primary btn-sm" data-nav="data-entry">মার্ক এড / CSV</button>' +
        '<button class="btn btn-violet btn-sm" data-nav="documents">মার্কশিট প্রিন্ট</button></div>' +
      '</div>' +
      '<div class="table-wrap"><table><thead><tr><th>মেধা স্থান</th><th>শিক্ষার্থী</th><th>শ্রেণি ও রোল</th><th>মোট নম্বর</th><th>GPA</th><th>গ্রেড</th><th>প্রিন্ট</th></tr></thead><tbody>' +
      (ranked.length ? ranked.map(function (row, idx) {
        return '<tr><td><strong>#' + bnDigits(idx + 1) + '</strong></td>' +
          '<td><strong>' + esc(row.st.fullName) + '</strong></td>' +
          '<td>' + esc(row.st.className) + ' • রোল ' + bnDigits(row.st.rollNumber) + '</td>' +
          '<td>' + bnDigits(row.obt) + ' / ' + bnDigits(row.full) + '</td>' +
          '<td><strong>' + bnDigits(row.g.gpa.toFixed(2)) + '</strong></td>' +
          '<td><span class="pill ' + (row.g.pass ? "pill-green" : "pill-red") + '">' + row.g.letter + '</span></td>' +
          '<td><button class="btn btn-soft btn-sm" data-print-res-st="' + row.st.id + '">PDF</button></td></tr>';
      }).join("") : '<tr><td colspan="7" class="text-muted">এখনও কোনো ফলাফল নেই। "ডাটা এন্ট্রি / CSV" থেকে নম্বর যুক্ত করুন।</td></tr>') +
      '</tbody></table></div></div>';
  }

  function viewDataEntry() {
    var subjects = availableSubjects();
    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<div><h3>দ্রুত মার্ক এন্ট্রি ও Google Sheet CSV ইমপোর্ট</h3><p class="text-xs text-muted">যেকোনো একটি বিষয়ের পূর্ণমান পরিবর্তন করলে শুধু ওই বিষয়ের পূর্ণমানই সবার জন্য আপডেট হবে।</p></div>' +
        '<button class="btn btn-primary" id="btn-save-batch-marks">ফলাফল সংরক্ষণ করুন</button>' +
      '</div>' +
      '<div class="form-grid mb-12">' +
        '<label class="field">পরীক্ষার নাম<input id="de-exam" value="' + esc(selectedExam || "মডেল টেস্ট") + '" /></label>' +
        '<label class="field">বিষয়<select id="de-subj">' + subjects.map(function (s) { return '<option>' + esc(s) + '</option>'; }).join("") + '</select></label>' +
        '<label class="field">এই বিষয়ের পূর্ণমান (সবার জন্য আপডেট)<input type="number" id="de-full" value="100" /></label>' +
        '<label class="field">Google Sheet CSV আপলোড<input type="file" id="de-csv" accept=".csv,text/csv" /></label>' +
      '</div>' +
      '<div class="table-wrap"><table><thead><tr><th>রোল</th><th>শিক্ষার্থীর নাম</th><th>প্রাপ্ত নম্বর</th></tr></thead><tbody>' +
      ((state.students || []).map(function (s) {
        return '<tr><td>' + bnDigits(s.rollNumber) + '</td><td>' + esc(s.fullName) + ' (' + esc(s.className) + ')</td><td><input type="number" step="0.5" class="de-mark-input" data-sid="' + s.id + '" placeholder="নম্বর লিখুন" style="max-width:140px;" /></td></tr>';
      }).join("") || '<tr><td colspan="3" class="text-muted">আগে শিক্ষার্থী যুক্ত করুন।</td></tr>') +
      '</tbody></table></div></div>';
  }

  function viewDocuments() {
    var st = studentById(docPreviewStudentId) || (state.students || [])[0] || null;
    var exams = availableExams();
    return '<div class="card">' +
      '<h3 class="mb-12">মার্কশিট, চারিত্রিক সনদ, প্রত্যয়ন পত্র ও সার্টিফিকেট প্রিন্ট</h3>' +
      '<div class="form-grid mb-12">' +
        '<label class="field">শিক্ষার্থী নির্বাচন<select id="doc-st">' +
          (state.students || []).map(function (s) {
            return '<option value="' + s.id + '" ' + (st && st.id === s.id ? "selected" : "") + '>' + esc(s.fullName) + ' (' + esc(s.className) + ', রোল ' + bnDigits(s.rollNumber) + ')</option>';
          }).join("") + '</select></label>' +
        '<label class="field">নথির ধরন<select id="doc-type">' +
          '<option value="marksheet" ' + (docPreviewType === "marksheet" ? "selected" : "") + '>একাডেমিক মার্কশিট</option>' +
          '<option value="character" ' + (docPreviewType === "character" ? "selected" : "") + '>চারিত্রিক সনদপত্র</option>' +
          '<option value="attestation" ' + (docPreviewType === "attestation" ? "selected" : "") + '>প্রত্যয়ন পত্র</option>' +
          '<option value="certificate" ' + (docPreviewType === "certificate" ? "selected" : "") + '>কৃতিত্ব সনদপত্র</option>' +
        '</select></label>' +
        '<label class="field">পরীক্ষা (মার্কশিটের জন্য)<select id="doc-exam"><option value="">সকল পরীক্ষা</option>' +
          exams.map(function (e) { return '<option ' + (docPreviewExam === e ? "selected" : "") + '>' + esc(e) + '</option>'; }).join("") + '</select></label>' +
      '</div>' +
      '<div class="flex gap-8 mb-16">' +
        '<button class="btn btn-primary" id="btn-print-doc" ' + (!st ? "disabled" : "") + '>🖨️ প্রিন্ট / PDF সংরক্ষণ</button>' +
      '</div>' +
      (st ? buildDocumentHtml(st, docPreviewType, docPreviewExam) : '<p class="text-muted">নথি তৈরি করতে অন্তত একজন শিক্ষার্থী যুক্ত করুন।</p>') +
    '</div>';
  }

  function viewFees() {
    var rows = (state.students || []).map(function (s) {
      var paid = (state.feePayments || []).filter(function (p) {
        return String(p.studentId) === String(s.id) && p.year === feeYear && p.month === feeMonth;
      }).reduce(function (a, p) { return a + Number(p.amountPaid || 0); }, 0);
      return { st: s, paid: paid, due: Math.max(0, Number(s.monthlyFee || 0) - paid) };
    });

    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<div class="flex gap-8">' +
          '<select id="fee-month" style="max-width:150px;">' + MONTHS_BN.map(function (m, i) { return '<option value="' + (i + 1) + '" ' + (feeMonth === i + 1 ? "selected" : "") + '>' + m + '</option>'; }).join("") + '</select>' +
          '<input id="fee-year" type="number" value="' + feeYear + '" style="max-width:110px;" />' +
        '</div>' +
      '</div>' +
      '<div class="table-wrap"><table><thead><tr><th>শিক্ষার্থী</th><th>নির্ধারিত বেতন</th><th>আদায়</th><th>বকেয়া</th><th>কাজ</th></tr></thead><tbody>' +
      (rows.length ? rows.map(function (r) {
        return '<tr><td><strong>' + esc(r.st.fullName) + '</strong><div class="text-xs text-muted">' + esc(r.st.className) + ' • রোল ' + bnDigits(r.st.rollNumber) + '</div></td>' +
          '<td>' + fmtTaka(r.st.monthlyFee) + '</td><td>' + fmtTaka(r.paid) + '</td>' +
          '<td><span class="pill ' + (r.due > 0 ? "pill-red" : "pill-green") + '">' + (r.due > 0 ? fmtTaka(r.due) : "পরিশোধিত") + '</span></td>' +
          '<td><button class="btn btn-primary btn-sm" data-pay-st="' + r.st.id + '" data-pay-due="' + r.due + '">আদায় করুন</button></td></tr>';
      }).join("") : '<tr><td colspan="5" class="text-muted">কোনো শিক্ষার্থী নেই।</td></tr>') +
      '</tbody></table></div></div>';
  }

  function viewAdmissions() {
    var list = (state.admissionApplications || []).filter(function (a) {
      return admissionFilter === "ALL" || a.status === admissionFilter;
    });
    var admUrl = location.origin + location.pathname + "#admission";
    return '<div class="card">' +
      '<div class="flex-between flex-wrap gap-10 mb-12">' +
        '<div class="chip-row">' +
          [["ALL","সব"],["PENDING","অপেক্ষমাণ"],["APPROVED","অনুমোদিত"],["REJECTED","বাতিল"]].map(function (f) {
            return '<button class="chip-btn ' + (admissionFilter === f[0] ? "active" : "") + '" data-af="' + f[0] + '">' + f[1] + '</button>';
          }).join("") +
        '</div>' +
        '<button class="btn btn-soft btn-sm" id="btn-copy-adm-url">ভর্তি লিংক কপি</button>' +
      '</div>' +
      '<p class="text-xs text-muted mb-12">সরাসরি অনলাইন ভর্তি লিংক: <span class="mono">' + esc(admUrl) + '</span></p>' +
      (list.length ? list.map(function (a) {
        var pCls = a.status === "APPROVED" ? "pill-green" : a.status === "REJECTED" ? "pill-red" : "pill-amber";
        var pLbl = a.status === "APPROVED" ? "অনুমোদিত" : a.status === "REJECTED" ? "বাতিল" : "অপেক্ষমাণ";
        return '<div class="card" style="margin-top:10px;">' +
          '<div class="flex-between flex-wrap gap-8">' +
            '<div><strong>' + esc(a.fullName) + '</strong> • ' + esc(a.className) + (a.section ? " (" + esc(a.section) + ")" : "") +
              '<div class="text-xs text-muted">আইডি: ' + esc(a.applicationCode) + ' • অভিভাবক: ' + esc(a.guardianName) + ' (' + esc(bnDigits(a.guardianPhone)) + ')</div></div>' +
            '<span class="pill ' + pCls + '">' + pLbl + '</span>' +
          '</div>' +
          '<div class="flex flex-wrap gap-8 mt-8">' +
            '<button class="btn btn-outline btn-sm" data-adm-detail="' + a.id + '">সব তথ্য দেখুন</button>' +
            (a.status === "PENDING" ? '<button class="btn btn-green btn-sm" data-adm-approve="' + a.id + '">অনুমোদন করুন</button><button class="btn btn-danger btn-sm" data-adm-reject="' + a.id + '">বাতিল</button>' : '') +
            '<a class="btn btn-soft btn-sm" href="tel:' + esc(a.guardianPhone) + '">কল</a>' +
            '<a class="btn btn-green btn-sm" href="' + esc(waUrl(a.guardianPhone, "CBS Physics ভর্তি আবেদন " + a.applicationCode)) + '" target="_blank" rel="noopener">WhatsApp</a>' +
          '</div></div>';
      }).join("") : '<p class="text-muted">কোনো ভর্তি আবেদন নেই।</p>') + '</div>';
  }

  function viewChat() {
    var grouped = {};
    (state.chats || []).forEach(function (c) {
      grouped[c.studentId] = grouped[c.studentId] || [];
      grouped[c.studentId].push(c);
    });
    var keys = Object.keys(grouped).sort(function (a, b) {
      var la = grouped[a][grouped[a].length - 1].time;
      var lb = grouped[b][grouped[b].length - 1].time;
      return lb - la;
    });
    if (!activeChatStudentId && keys.length) activeChatStudentId = keys[0];
    var activeMsgs = (grouped[activeChatStudentId] || []).slice().sort(function (a, b) { return a.time - b.time; });
    var sample = activeMsgs[0] || null;

    return '<div class="chat-shell">' +
      '<div class="chat-list"><h4 class="mb-8">কথোপকথন (' + bnDigits(keys.length) + ')</h4>' +
        (keys.length ? keys.map(function (sid) {
          var arr = grouped[sid];
          var last = arr[arr.length - 1];
          var un = arr.filter(function (m) { return m.senderType !== "teacher" && !m.read; }).length;
          return '<button class="chat-thread-btn ' + (String(activeChatStudentId) === String(sid) ? "active" : "") + '" data-chat-sid="' + sid + '">' +
            '<span class="avatar">' + esc((last.studentName || "শ").charAt(0)) + '</span>' +
            '<div style="min-width:0;flex:1;"><div class="flex-between"><strong>' + esc(last.studentName) + '</strong>' + (un > 0 ? '<span class="pill pill-pink">' + bnDigits(un) + '</span>' : '') + '</div>' +
              '<div class="text-xs text-muted" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(last.message) + '</div></div></button>';
        }).join("") : '<p class="text-sm text-muted">এখনও কোনো চ্যাট আসেনি।</p>') +
      '</div>' +
      '<div class="chat-window">' +
        (sample ?
          '<div class="flex-between" style="padding:12px 14px;border-bottom:1px solid var(--border);">' +
            '<div><strong>' + esc(sample.studentName) + '</strong><div class="text-xs text-muted">' + esc(sample.className) + ' • রোল ' + bnDigits(sample.rollNumber) + '</div></div>' +
            '<div class="flex gap-6">' +
              (sample.phone ? '<a class="btn btn-outline btn-sm" href="tel:' + esc(sample.phone) + '">কল</a><a class="btn btn-green btn-sm" href="' + esc(waUrl(sample.phone, "CBS Physics:")) + '" target="_blank" rel="noopener">WA</a>' : '') +
            '</div></div>' +
          '<div class="chat-messages" id="t-chat-msgs">' +
            activeMsgs.map(function (m) {
              var me = m.senderType === "teacher";
              return '<div class="bubble-row ' + (me ? "me" : "them") + '"><div class="bubble ' + (me ? "me" : "them") + '">' +
                esc(m.message) + '<div class="bubble-meta">' + (me ? "আপনি" : esc(sample.studentName)) + ' • ' + fmtTime(m.time) + '</div></div></div>';
            }).join("") +
          '</div>' +
          '<form class="chat-composer" id="t-chat-form"><input id="t-chat-input" placeholder="উত্তর লিখুন..." required /><button class="btn btn-primary" type="submit">পাঠান</button></form>'
          : '<div style="padding:40px;text-align:center;" class="text-muted">বাম দিক থেকে একজন শিক্ষার্থী নির্বাচন করুন।</div>') +
      '</div></div>';
  }

  function viewRoutine() {
    return '<div class="card">' +
      '<div class="flex-between mb-12"><h3>সাপ্তাহিক ক্লাস রুটিন</h3><button class="btn btn-primary btn-sm" id="btn-add-rt">+ রুটিন যোগ</button></div>' +
      ((state.classRoutines || []).length ? '<div class="table-wrap"><table><thead><tr><th>বার</th><th>সময়</th><th>বিষয়</th><th>শ্রেণি</th><th>মুছুন</th></tr></thead><tbody>' +
        state.classRoutines.map(function (r) {
          return '<tr><td>' + esc(DAYS_BN[r.dayOfWeek] || "") + '</td><td>' + esc(r.startTime) + '</td><td><strong>' + esc(r.subject) + '</strong></td><td>' + esc(r.className) + '</td><td><button class="btn btn-danger btn-sm" data-del-rt="' + r.id + '">মুছুন</button></td></tr>';
        }).join("") + '</tbody></table></div>' : '<p class="text-muted">কোনো রুটিন নেই।</p>') +
      '</div>' +
      '<div class="card">' +
        '<div class="flex-between mb-12"><h3>আসন্ন পরীক্ষার সূচি</h3><button class="btn btn-blue btn-sm" id="btn-add-sch">+ পরীক্ষা যোগ</button></div>' +
        ((state.examSchedules || []).length ? '<div class="table-wrap"><table><thead><tr><th>পরীক্ষা</th><th>বিষয়</th><th>তারিখ</th><th>পূর্ণমান</th><th>মুছুন</th></tr></thead><tbody>' +
          state.examSchedules.map(function (s) {
            return '<tr><td><strong>' + esc(s.title) + '</strong></td><td>' + esc(s.subject) + '</td><td>' + bnDigits(s.examDate) + '</td><td>' + bnDigits(s.fullMarks) + '</td><td><button class="btn btn-danger btn-sm" data-del-sch="' + s.id + '">মুছুন</button></td></tr>';
          }).join("") + '</tbody></table></div>' : '<p class="text-muted">কোনো পরীক্ষা যুক্ত নেই।</p>') +
      '</div>';
  }

  function viewRecycle() {
    var bin = state.recycleBin || [];
    return '<div class="card"><div class="flex-between mb-12"><h3>রিসাইকেল বিন (' + bnDigits(bin.length) + ')</h3>' +
      (bin.length ? '<button class="btn btn-danger btn-sm" id="btn-empty-bin">সব খালি করুন</button>' : '') + '</div>' +
      (bin.length ? bin.map(function (item) {
        return '<div class="card" style="margin-top:8px;"><div class="flex-between"><div><strong>' + esc(item.label) + '</strong><div class="text-xs text-muted">' + esc(item.type) + ' • ' + fmtTime(item.deletedAt) + '</div></div>' +
          '<div class="flex gap-6"><button class="btn btn-green btn-sm" data-restore-bin="' + item.id + '">পুনরুদ্ধার</button><button class="btn btn-danger btn-sm" data-purge-bin="' + item.id + '">স্থায়ীভাবে মুছুন</button></div></div></div>';
      }).join("") : '<p class="text-muted">রিসাইকেল বিন খালি।</p>') + '</div>';
  }

  function viewBackup() {
    var base = location.origin + location.pathname;
    var links = [
      ["মূল ওয়েব অ্যাপ (Chrome)", base],
      ["ফলাফল ও মেধা তালিকা", base + "#results"],
      ["ডাটা এন্ট্রি / CSV", base + "#data-entry"],
      ["অনলাইন ভর্তি ফর্ম", base + "#admission"],
      ["ভর্তি অনুমোদন প্যানেল", base + "#admission-review"],
      ["শিক্ষার্থী চ্যাট ইনবক্স", base + "#chat"]
    ];
    return '<div class="card">' +
      '<h3 class="mb-8">Android অ্যাপের সাথে ব্যাকআপ সিঙ্ক (JSON)</h3>' +
      '<p class="text-sm text-muted mb-12">Android অ্যাপ থেকে এক্সপোর্ট করা ব্যাকআপ JSON এখানে ইমপোর্ট করলেই আপনার সকল শিক্ষার্থী, ফলাফল, হাজিরা, বেতন ও রুটিন Chrome ব্রাউজারে চলে আসবে।</p>' +
      '<div class="flex flex-wrap gap-10">' +
        '<button class="btn btn-primary" id="btn-export-json">⬇️ ব্যাকআপ JSON ডাউনলোড</button>' +
        '<label class="btn btn-blue" style="cursor:pointer;">⬆️ ব্যাকআপ JSON ইমপোর্ট<input type="file" id="inp-import-json" accept=".json,application/json" style="display:none;" /></label>' +
      '</div></div>' +
      '<div class="card">' +
        '<h3 class="mb-8">প্রতিটি পাতার সরাসরি WWW / Chrome লিংক</h3>' +
        links.map(function (l) {
          return '<div class="flex-between flex-wrap gap-8 mb-8" style="padding:10px;background:var(--surface-soft);border-radius:12px;">' +
            '<div><strong>' + l[0] + '</strong><div class="text-xs mono text-muted">' + esc(l[1]) + '</div></div>' +
            '<button class="btn btn-soft btn-sm" data-copy-url="' + esc(l[1]) + '">কপি</button></div>';
        }).join("") +
      '</div>';
  }

  // ---------- Bind Events ----------
  function bindCurrentView() {
    var searchEl = document.getElementById("st-search");
    if (searchEl) searchEl.addEventListener("input", function (e) { studentSearch = e.target.value; render(); });
    var fcEl = document.getElementById("st-filter-class");
    if (fcEl) fcEl.addEventListener("change", function (e) { studentFilterClass = e.target.value; render(); });

    var addStBtn = document.getElementById("btn-add-student");
    if (addStBtn) addStBtn.addEventListener("click", function () { openStudentModal(null); });
    document.querySelectorAll("[data-edit-st]").forEach(function (b) {
      b.addEventListener("click", function () { openStudentModal(studentById(b.getAttribute("data-edit-st"))); });
    });
    document.querySelectorAll("[data-doc-st]").forEach(function (b) {
      b.addEventListener("click", function () {
        docPreviewStudentId = b.getAttribute("data-doc-st");
        navigate("documents");
      });
    });
    document.querySelectorAll("[data-del-st]").forEach(function (b) {
      b.addEventListener("click", function () {
        var st = studentById(b.getAttribute("data-del-st"));
        if (!st) return;
        addToRecycle("student", st.fullName, st);
        state.students = state.students.filter(function (x) { return String(x.id) !== String(st.id); });
        saveData();
        showToast("শিক্ষার্থী রিসাইকেল বিনে পাঠানো হয়েছে।");
        render();
      });
    });

    // Attendance
    var attDate = document.getElementById("att-date");
    if (attDate) attDate.addEventListener("change", function (e) { attendanceDate = e.target.value; render(); });
    document.querySelectorAll("[data-att-st]").forEach(function (b) {
      b.addEventListener("click", function () {
        setAttendance(b.getAttribute("data-att-st"), attendanceDate, b.getAttribute("data-att-val"));
        saveData();
        render();
      });
    });
    var allP = document.getElementById("btn-all-present");
    if (allP) allP.addEventListener("click", function () {
      (state.students || []).forEach(function (s) { setAttendance(s.id, attendanceDate, "PRESENT"); });
      saveData();
      showToast("সবাইকে উপস্থিত চিহ্নিত করা হয়েছে।");
      render();
    });

    // Results
    var reFilter = document.getElementById("res-exam-filter");
    if (reFilter) reFilter.addEventListener("change", function (e) { selectedExam = e.target.value; render(); });
    document.querySelectorAll("[data-print-res-st]").forEach(function (b) {
      b.addEventListener("click", function () {
        var st = studentById(b.getAttribute("data-print-res-st"));
        if (st) printDoc(buildDocumentHtml(st, "marksheet", selectedExam));
      });
    });

    // Data entry / CSV
    var saveMarksBtn = document.getElementById("btn-save-batch-marks");
    if (saveMarksBtn) {
      saveMarksBtn.addEventListener("click", function () {
        var examName = document.getElementById("de-exam").value.trim() || "মডেল টেস্ট";
        var subject = document.getElementById("de-subj").value;
        var fullMarks = Number(document.getElementById("de-full").value || 100);
        // Update ONLY this subject's fullMarks across all students in this exam
        (state.examResults || []).forEach(function (r) {
          if (r.examName === examName && r.subject === subject) r.fullMarks = fullMarks;
        });
        var saved = 0;
        document.querySelectorAll(".de-mark-input").forEach(function (inp) {
          if (inp.value === "") return;
          var sid = inp.getAttribute("data-sid");
          var obt = Number(inp.value);
          var existing = (state.examResults || []).find(function (r) {
            return String(r.studentId) === String(sid) && r.examName === examName && r.subject === subject;
          });
          if (existing) {
            existing.obtainedMarks = obt;
            existing.fullMarks = fullMarks;
          } else {
            state.examResults.push({
              id: genId() + saved,
              studentId: Number(sid),
              examName: examName,
              subject: subject,
              obtainedMarks: obt,
              fullMarks: fullMarks,
              examDate: todayIso(),
              remarks: "",
              createdAt: Date.now()
            });
          }
          saved++;
        });
        selectedExam = examName;
        saveData();
        showToast(bnDigits(saved) + " জনের নম্বর সংরক্ষিত হয়েছে!");
      });
    }
    var csvInp = document.getElementById("de-csv");
    if (csvInp) {
      csvInp.addEventListener("change", function (e) {
        var file = e.target.files[0];
        if (!file) return;
        var reader = new FileReader();
        reader.onload = function () {
          var lines = String(reader.result || "").split(/\r?\n/).filter(function (l) { return l.trim(); });
          if (lines.length < 2) return showToast("CSV ফাইলে পর্যাপ্ত তথ্য নেই।");
          var headers = lines[0].split(",").map(function (h) { return h.replace(/^"|"$/g, "").trim(); });
          var nameIdx = headers.findIndex(function (h) { return /name|নাম/i.test(h); });
          var rollIdx = headers.findIndex(function (h) { return /roll|রোল/i.test(h); });
          var subjIdx = headers.findIndex(function (h, i) { return i !== nameIdx && i !== rollIdx; });
          if (subjIdx >= 0) {
            var map = {};
            for (var i = 1; i < lines.length; i++) {
              var cols = lines[i].split(",").map(function (c) { return c.replace(/^"|"$/g, "").trim(); });
              var roll = rollIdx >= 0 ? asciiDigits(cols[rollIdx]) : "";
              var nm = nameIdx >= 0 ? cols[nameIdx].toLowerCase() : "";
              var mark = asciiDigits(cols[subjIdx]);
              var st = (state.students || []).find(function (s) {
                return (roll && asciiDigits(s.rollNumber) === roll) || (nm && s.fullName.toLowerCase().includes(nm));
              });
              if (st && mark !== "" && !isNaN(Number(mark))) map[st.id] = mark;
            }
            document.querySelectorAll(".de-mark-input").forEach(function (inp) {
              var sid = inp.getAttribute("data-sid");
              if (map[sid] != null) inp.value = map[sid];
            });
            showToast("CSV থেকে নম্বর টেবিলে বসানো হয়েছে — এখন 'ফলাফল সংরক্ষণ করুন' চাপুন।");
          }
        };
        reader.readAsText(file, "UTF-8");
      });
    }

    // Documents
    ["doc-st", "doc-type", "doc-exam"].forEach(function (id) {
      var el = document.getElementById(id);
      if (el) el.addEventListener("change", function () {
        docPreviewStudentId = document.getElementById("doc-st").value;
        docPreviewType = document.getElementById("doc-type").value;
        docPreviewExam = document.getElementById("doc-exam").value;
        render();
      });
    });
    var printBtn = document.getElementById("btn-print-doc");
    if (printBtn) printBtn.addEventListener("click", function () {
      var st = studentById(docPreviewStudentId) || state.students[0];
      if (!st) return;
      state.docConfig.nextSerial = (state.docConfig.nextSerial || 1001) + 1;
      saveData();
      printDoc(buildDocumentHtml(st, docPreviewType, docPreviewExam));
    });

    // Fees
    var fm = document.getElementById("fee-month");
    if (fm) fm.addEventListener("change", function (e) { feeMonth = Number(e.target.value); render(); });
    var fy = document.getElementById("fee-year");
    if (fy) fy.addEventListener("change", function (e) { feeYear = Number(e.target.value); render(); });
    document.querySelectorAll("[data-pay-st]").forEach(function (b) {
      b.addEventListener("click", function () {
        var st = studentById(b.getAttribute("data-pay-st"));
        var due = Number(b.getAttribute("data-pay-due") || 0);
        if (!st) return;
        var amt = prompt(st.fullName + " — আদায়ের পরিমাণ (৳):", String(due > 0 ? due : st.monthlyFee));
        if (amt === null) return;
        var num = Number(asciiDigits(amt));
        if (isNaN(num) || num <= 0) return showToast("সঠিক পরিমাণ লিখুন।");
        state.feePayments.push({
          id: genId(), studentId: st.id, year: feeYear, month: feeMonth,
          amountPaid: num, paymentDate: todayIso(), paymentMethod: "নগদ",
          receiptNo: "RCP-" + String(Date.now()).slice(-5), notes: "", createdAt: Date.now()
        });
        saveData();
        showToast("বেতন আদায় সংরক্ষিত হয়েছে!");
        render();
      });
    });

    // Admissions
    document.querySelectorAll("[data-af]").forEach(function (b) {
      b.addEventListener("click", function () { admissionFilter = b.getAttribute("data-af"); render(); });
    });
    var cpAdm = document.getElementById("btn-copy-adm-url");
    if (cpAdm) cpAdm.addEventListener("click", function () { copyText(location.origin + location.pathname + "#admission", "অনলাইন ভর্তি লিংক"); });
    document.querySelectorAll("[data-adm-detail]").forEach(function (b) {
      b.addEventListener("click", function () {
        var app = state.admissionApplications.find(function (x) { return String(x.id) === b.getAttribute("data-adm-detail"); });
        if (!app) return;
        openModal(
          '<h3 class="mb-12">' + esc(app.fullName) + ' — সম্পূর্ণ তথ্য</h3>' +
          '<div class="text-sm" style="display:grid;gap:6px;">' +
            '<div>আবেদন আইডি: <strong>' + esc(app.applicationCode) + '</strong></div>' +
            '<div>শ্রেণি: <strong>' + esc(app.className + (app.section ? " (" + app.section + ")" : "")) + '</strong></div>' +
            '<div>লিঙ্গ: <strong>' + esc(app.gender || "-") + '</strong> • রক্ত: <strong>' + esc(app.bloodGroup || "-") + '</strong></div>' +
            '<div>অভিভাবক: <strong>' + esc(app.guardianName) + '</strong> (' + esc(bnDigits(app.guardianPhone)) + ')</div>' +
            (app.dateOfBirth ? '<div>জন্ম তারিখ: <strong>' + esc(app.dateOfBirth) + '</strong></div>' : '') +
            (app.previousSchool ? '<div>পূর্ববর্তী স্কুল: <strong>' + esc(app.previousSchool) + '</strong></div>' : '') +
            (app.address ? '<div>ঠিকানা: <strong>' + esc(app.address) + '</strong></div>' : '') +
            (app.notes ? '<div>নোট: <strong>' + esc(app.notes) + '</strong></div>' : '') +
          '</div>' +
          '<div class="flex flex-wrap gap-8 mt-16">' +
            (app.status === "PENDING" ? '<button class="btn btn-green btn-sm" id="md-approve">অনুমোদন করুন</button><button class="btn btn-danger btn-sm" id="md-reject">বাতিল</button>' : '') +
            '<button class="btn btn-outline btn-sm" id="md-close">বন্ধ করুন</button>' +
          '</div>',
          function () {
            document.getElementById("md-close").addEventListener("click", closeModal);
            var ma = document.getElementById("md-approve");
            if (ma) ma.addEventListener("click", function () { closeModal(); approveAdmission(app); });
            var mr = document.getElementById("md-reject");
            if (mr) mr.addEventListener("click", function () { app.status = "REJECTED"; saveData(); closeModal(); render(); });
          }
        );
      });
    });
    document.querySelectorAll("[data-adm-approve]").forEach(function (b) {
      b.addEventListener("click", function () {
        var app = state.admissionApplications.find(function (x) { return String(x.id) === b.getAttribute("data-adm-approve"); });
        if (app) approveAdmission(app);
      });
    });
    document.querySelectorAll("[data-adm-reject]").forEach(function (b) {
      b.addEventListener("click", function () {
        var app = state.admissionApplications.find(function (x) { return String(x.id) === b.getAttribute("data-adm-reject"); });
        if (app) { app.status = "REJECTED"; saveData(); render(); }
      });
    });

    // Chat
    document.querySelectorAll("[data-chat-sid]").forEach(function (b) {
      b.addEventListener("click", function () {
        activeChatStudentId = b.getAttribute("data-chat-sid");
        (state.chats || []).forEach(function (c) {
          if (String(c.studentId) === String(activeChatStudentId)) c.read = true;
        });
        saveData();
        render();
      });
    });
    var tcf = document.getElementById("t-chat-form");
    if (tcf) {
      var tcm = document.getElementById("t-chat-msgs");
      if (tcm) tcm.scrollTop = tcm.scrollHeight;
      tcf.addEventListener("submit", function (e) {
        e.preventDefault();
        var txt = document.getElementById("t-chat-input").value.trim();
        var sample = (state.chats || []).find(function (c) { return String(c.studentId) === String(activeChatStudentId); });
        if (!txt || !sample) return;
        state.chats.push({
          id: genId(), studentId: sample.studentId, displayId: sample.displayId,
          studentName: sample.studentName, className: sample.className,
          rollNumber: sample.rollNumber, phone: sample.phone,
          senderType: "teacher", message: txt, time: Date.now(), read: true
        });
        saveData();
        render();
      });
    }

    // Routine / Exam Schedules
    var art = document.getElementById("btn-add-rt");
    if (art) art.addEventListener("click", function () {
      openModal(
        '<h3 class="mb-12">নতুন ক্লাস রুটিন</h3>' +
        '<form id="rt-form" style="display:grid;gap:10px;">' +
          '<label class="field">বার<select id="rt-day">' + DAYS_BN.map(function (d, i) { return '<option value="' + i + '">' + d + '</option>'; }).join("") + '</select></label>' +
          '<label class="field">সময়<input id="rt-time" placeholder="4:00 PM" required /></label>' +
          '<label class="field">বিষয়<input id="rt-subj" value="পদার্থবিজ্ঞান" required /></label>' +
          '<label class="field">শ্রেণি<select id="rt-cls">' + allClasses().map(function (c) { return '<option>' + esc(c) + '</option>'; }).join("") + '</select></label>' +
          '<div class="flex gap-8"><button class="btn btn-primary" type="submit">সংরক্ষণ</button><button class="btn btn-outline" type="button" id="rt-cancel">বাতিল</button></div>' +
        '</form>',
        function () {
          document.getElementById("rt-cancel").addEventListener("click", closeModal);
          document.getElementById("rt-form").addEventListener("submit", function (e) {
            e.preventDefault();
            state.classRoutines.push({
              id: genId(), dayOfWeek: Number(document.getElementById("rt-day").value),
              startTime: document.getElementById("rt-time").value.trim(), endTime: "",
              subject: document.getElementById("rt-subj").value.trim(),
              className: document.getElementById("rt-cls").value, roomOrBatch: "", note: "", createdAt: Date.now()
            });
            saveData(); closeModal(); render();
          });
        }
      );
    });
    document.querySelectorAll("[data-del-rt]").forEach(function (b) {
      b.addEventListener("click", function () {
        state.classRoutines = state.classRoutines.filter(function (r) { return String(r.id) !== b.getAttribute("data-del-rt"); });
        saveData(); render();
      });
    });
    var asch = document.getElementById("btn-add-sch");
    if (asch) asch.addEventListener("click", function () {
      openModal(
        '<h3 class="mb-12">নতুন পরীক্ষার সূচি</h3>' +
        '<form id="sch-form" style="display:grid;gap:10px;">' +
          '<label class="field">পরীক্ষার নাম<input id="sc-title" required /></label>' +
          '<label class="field">বিষয়<input id="sc-subj" value="পদার্থবিজ্ঞান" required /></label>' +
          '<label class="field">তারিখ<input type="date" id="sc-date" value="' + todayIso() + '" required /></label>' +
          '<label class="field">পূর্ণমান<input type="number" id="sc-full" value="100" required /></label>' +
          '<div class="flex gap-8"><button class="btn btn-blue" type="submit">সংরক্ষণ</button><button class="btn btn-outline" type="button" id="sc-cancel">বাতিল</button></div>' +
        '</form>',
        function () {
          document.getElementById("sc-cancel").addEventListener("click", closeModal);
          document.getElementById("sch-form").addEventListener("submit", function (e) {
            e.preventDefault();
            state.examSchedules.push({
              id: genId(), title: document.getElementById("sc-title").value.trim(),
              subject: document.getElementById("sc-subj").value.trim(), className: "",
              fullMarks: Number(document.getElementById("sc-full").value || 100),
              examDate: document.getElementById("sc-date").value, examTime: "", syllabus: "", createdAt: Date.now()
            });
            saveData(); closeModal(); render();
          });
        }
      );
    });
    document.querySelectorAll("[data-del-sch]").forEach(function (b) {
      b.addEventListener("click", function () {
        state.examSchedules = state.examSchedules.filter(function (s) { return String(s.id) !== b.getAttribute("data-del-sch"); });
        saveData(); render();
      });
    });

    // Recycle Bin
    document.querySelectorAll("[data-restore-bin]").forEach(function (b) {
      b.addEventListener("click", function () {
        var id = b.getAttribute("data-restore-bin");
        var item = (state.recycleBin || []).find(function (x) { return String(x.id) === id; });
        if (!item) return;
        if (item.type === "student" && item.payload) state.students.push(item.payload);
        state.recycleBin = state.recycleBin.filter(function (x) { return String(x.id) !== id; });
        saveData(); showToast("তথ্য পুনরুদ্ধার করা হয়েছে!"); render();
      });
    });
    document.querySelectorAll("[data-purge-bin]").forEach(function (b) {
      b.addEventListener("click", function () {
        var id = b.getAttribute("data-purge-bin");
        state.recycleBin = state.recycleBin.filter(function (x) { return String(x.id) !== id; });
        saveData(); render();
      });
    });
    var emptyBin = document.getElementById("btn-empty-bin");
    if (emptyBin) emptyBin.addEventListener("click", function () { state.recycleBin = []; saveData(); render(); });

    // Backup & Links
    var expBtn = document.getElementById("btn-export-json");
    if (expBtn) expBtn.addEventListener("click", function () {
      var payload = {
        app: "CBS Physics",
        exportedAt: todayIso(),
        exportedAtMillis: Date.now(),
        students: state.students,
        attendance: state.attendance,
        examResults: state.examResults,
        feePayments: state.feePayments,
        admissionApplications: state.admissionApplications,
        examSchedules: state.examSchedules,
        classRoutines: state.classRoutines,
        customClasses: state.customClasses
      };
      var blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
      var a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = "CBS-Physics-Backup-" + todayIso() + ".json";
      a.click();
      URL.revokeObjectURL(a.href);
      showToast("ব্যাকআপ JSON ডাউনলোড হয়েছে!");
    });
    var impInp = document.getElementById("inp-import-json");
    if (impInp) impInp.addEventListener("change", function (e) {
      var file = e.target.files[0];
      if (!file) return;
      var reader = new FileReader();
      reader.onload = function () {
        try {
          var data = JSON.parse(String(reader.result || "").replace(/^\uFEFF/, ""));
          if (!Array.isArray(data.students)) throw new Error("invalid");
          state.students = data.students;
          state.attendance = Array.isArray(data.attendance) ? data.attendance : [];
          state.examResults = Array.isArray(data.examResults) ? data.examResults : (Array.isArray(data.results) ? data.results : []);
          state.feePayments = Array.isArray(data.feePayments) ? data.feePayments : (Array.isArray(data.payments) ? data.payments : []);
          state.admissionApplications = Array.isArray(data.admissionApplications) ? data.admissionApplications : [];
          state.examSchedules = Array.isArray(data.examSchedules) ? data.examSchedules : [];
          state.classRoutines = Array.isArray(data.classRoutines) ? data.classRoutines : [];
          state.customClasses = Array.isArray(data.customClasses) ? data.customClasses : [];
          saveData();
          showToast(bnDigits(state.students.length) + " জন শিক্ষার্থীর ব্যাকআপ সফলভাবে ইমপোর্ট হয়েছে!");
          render();
        } catch (err) {
          showToast("সঠিক CBS Physics ব্যাকআপ JSON ফাইল নির্বাচন করুন।");
        }
      };
      reader.readAsText(file, "UTF-8");
    });
    document.querySelectorAll("[data-copy-url]").forEach(function (b) {
      b.addEventListener("click", function () { copyText(b.getAttribute("data-copy-url"), "ওয়েব লিংক"); });
    });
  }

  function setAttendance(studentId, date, status) {
    state.attendance = state.attendance || [];
    var ex = state.attendance.find(function (a) { return String(a.studentId) === String(studentId) && a.date === date; });
    if (ex) { ex.status = status; ex.updatedAt = Date.now(); }
    else state.attendance.push({ id: genId(), studentId: Number(studentId), date: date, status: status, note: "", updatedAt: Date.now() });
  }

  function approveAdmission(app) {
    var roll = prompt(app.fullName + "-এর জন্য রোল নম্বর দিন:", "");
    if (roll === null || !roll.trim()) return;
    var fee = prompt("মাসিক বেতন (৳):", "500");
    var feeNum = Number(asciiDigits(fee || "0")) || 0;
    state.students.push({
      id: genId(), fullName: app.fullName, className: app.className,
      section: app.section || "", rollNumber: roll.trim(),
      gender: app.gender || "ছাত্র", guardianName: app.guardianName,
      guardianPhone: app.guardianPhone, address: app.address || "",
      dateOfBirth: app.dateOfBirth || "", bloodGroup: app.bloodGroup || "",
      monthlyFee: feeNum, admissionDate: todayIso(), notes: app.notes || "", createdAt: Date.now()
    });
    app.status = "APPROVED";
    saveData();
    showToast(app.fullName + "-এর ভর্তি অনুমোদিত হয়েছে!");
    render();
  }

  function openStudentModal(existing) {
    var isEdit = !!existing;
    var s = existing || { fullName: "", className: "৯ম শ্রেণি", section: "", rollNumber: "", gender: "ছাত্র", guardianName: "", guardianPhone: "", monthlyFee: 500, bloodGroup: "", address: "" };
    openModal(
      '<h3 class="mb-12">' + (isEdit ? "শিক্ষার্থীর তথ্য আপডেট" : "নতুন শিক্ষার্থী যুক্ত করুন") + '</h3>' +
      '<form id="st-modal-form" style="display:grid;gap:10px;">' +
        '<label class="field">পূর্ণ নাম *<input id="sm-name" value="' + esc(s.fullName) + '" required /></label>' +
        '<div class="form-grid">' +
          '<label class="field">শ্রেণি<select id="sm-class">' + allClasses().map(function (c) { return '<option ' + (s.className === c ? "selected" : "") + '>' + esc(c) + '</option>'; }).join("") + '</select></label>' +
          '<label class="field">রোল নম্বর *<input id="sm-roll" value="' + esc(s.rollNumber) + '" required /></label>' +
        '</div>' +
        '<div class="form-grid">' +
          '<label class="field">শাখা<input id="sm-sec" value="' + esc(s.section) + '" /></label>' +
          '<label class="field">মাসিক বেতন (৳)<input type="number" id="sm-fee" value="' + esc(s.monthlyFee) + '" /></label>' +
        '</div>' +
        '<label class="field">অভিভাবকের নাম *<input id="sm-gname" value="' + esc(s.guardianName) + '" required /></label>' +
        '<label class="field">অভিভাবকের মোবাইল *<input id="sm-gphone" type="tel" value="' + esc(s.guardianPhone) + '" required /></label>' +
        '<div class="form-grid">' +
          '<label class="field">রক্তের গ্রুপ<input id="sm-blood" value="' + esc(s.bloodGroup) + '" /></label>' +
          '<label class="field">ঠিকানা<input id="sm-addr" value="' + esc(s.address) + '" /></label>' +
        '</div>' +
        '<div class="flex gap-8 mt-8"><button class="btn btn-primary" type="submit">সংরক্ষণ</button><button class="btn btn-outline" type="button" id="sm-cancel">বাতিল</button></div>' +
      '</form>',
      function () {
        document.getElementById("sm-cancel").addEventListener("click", closeModal);
        document.getElementById("st-modal-form").addEventListener("submit", function (e) {
          e.preventDefault();
          var obj = {
            id: isEdit ? existing.id : genId(),
            fullName: document.getElementById("sm-name").value.trim(),
            className: document.getElementById("sm-class").value,
            section: document.getElementById("sm-sec").value.trim(),
            rollNumber: document.getElementById("sm-roll").value.trim(),
            gender: s.gender || "ছাত্র",
            guardianName: document.getElementById("sm-gname").value.trim(),
            guardianPhone: document.getElementById("sm-gphone").value.trim(),
            bloodGroup: document.getElementById("sm-blood").value.trim(),
            address: document.getElementById("sm-addr").value.trim(),
            monthlyFee: Number(document.getElementById("sm-fee").value || 0),
            admissionDate: s.admissionDate || todayIso(),
            createdAt: s.createdAt || Date.now()
          };
          if (isEdit) {
            var idx = state.students.findIndex(function (x) { return String(x.id) === String(existing.id); });
            if (idx >= 0) state.students[idx] = obj;
          } else {
            state.students.push(obj);
          }
          saveData(); closeModal(); showToast("শিক্ষার্থীর তথ্য সংরক্ষিত হয়েছে!"); render();
        });
      }
    );
  }

  // ---------- Main Render ----------
  function render() {
    var session = getSession();
    if (!session) {
      renderAuthScreen();
      return;
    }
    startIdleWatcher();
    if (session.role === "student") renderStudentPortal(session);
    else renderTeacherApp();
  }

  render();
})();
