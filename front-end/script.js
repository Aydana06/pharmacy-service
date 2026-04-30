const GATEWAY = "http://localhost:8080";

let AUTH = { token: null, role: null, userId: null, username: null };
let allMedicines = [];

const saved = sessionStorage.getItem("pharmacy_auth");
if (saved) {
  AUTH = JSON.parse(saved);
  showApp();
}

if (AUTH.role !== "ADMIN") {
  document.querySelector("[onclick=\"nav('users')\"]").style.display = "none";
}

// ── API helper ──────────────────────────────────────────
async function api(method, path, body) {
  const headers = { "Content-Type": "application/json" };
  if (AUTH.token) headers["Authorization"] = "Bearer " + AUTH.token;

  let res;
  try {
    res = await fetch(GATEWAY + path, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch (networkErr) {
    // Network-level failure (CORS, gateway down г.м)
    throw new Error(
      "Серверт холбогдож чадсангүй. Gateway ажиллаж байгаа эсэхийг шалгана уу. (" +
        networkErr.message +
        ")",
    );
  }

  if (res.status === 204) return null;

  // Хариу JSON биш байж болох тул найдвартай parse хийнэ
  let data;
  const ct = res.headers.get("content-type") || "";
  if (ct.includes("application/json")) {
    data = await res.json().catch(() => ({}));
  } else {
    const text = await res.text().catch(() => "");
    data = { detail: text || res.statusText };
  }

  if (!res.ok) {
    const msg =
      data.detail || data.error || data.message || `HTTP ${res.status}`;
    throw new Error(msg);
  }
  return data;
}

async function apiBlob(path, fallbackFilename = "report") {
  let res;
  try {
    res = await fetch(GATEWAY + path, {
      headers: { Authorization: "Bearer " + AUTH.token },
    });
  } catch (networkErr) {
    throw new Error("Татаж авахад алдаа гарлаа: " + networkErr.message);
  }
  if (!res.ok)
    throw new Error(`Татаж авахад алдаа гарлаа (HTTP ${res.status})`);

  // Content-type-аас файлын өргөтгөл тодорхойлно
  const ct = res.headers.get("content-type") || "";
  let ext = fallbackFilename.includes(".")
    ? ""
    : inferExt(ct, fallbackFilename);

  // Content-Disposition header-ийг найдвартай задлана
  // Дэмжих хэлбэрүүд: filename="foo.pdf"  |  filename*=UTF-8''foo.pdf  |  filename=foo.pdf
  const disposition = res.headers.get("content-disposition") || "";
  let headerName = "";
  const utf8Match = disposition.match(/filename\*=(?:UTF-8'')?([^;]+)/i);
  if (utf8Match) {
    headerName = decodeURIComponent(utf8Match[1].trim().replace(/^"|"$/g, ""));
  } else {
    const plain = disposition.match(/filename="?([^";]+)"?/i);
    if (plain) headerName = plain[1].trim();
  }

  const name = headerName || fallbackFilename + ext;
  const blob = await res.blob();
  return { blob, name };
}

function inferExt(contentType, fallback) {
  if (contentType.includes("pdf")) return ".pdf";
  if (
    contentType.includes("spreadsheet") ||
    contentType.includes("excel") ||
    contentType.includes("openxmlformats")
  )
    return ".xlsx";
  if (contentType.includes("csv")) return ".csv";
  // URL-аас таах
  if (fallback.includes("pdf")) return ".pdf";
  if (fallback.includes("excel") || fallback.includes("xlsx")) return ".xlsx";
  return "";
}

// ── AUTH ────────────────────────────────────────────────
function fillDemo(u, p) {
  document.getElementById("inp-username").value = u;
  document.getElementById("inp-password").value = p;
}

document.getElementById("btn-login").addEventListener("click", doLogin);
document.getElementById("inp-password").addEventListener("keydown", (e) => {
  if (e.key === "Enter") doLogin();
});

async function doLogin() {
  const btn = document.getElementById("btn-login");
  const err = document.getElementById("login-error");
  const username = document.getElementById("inp-username").value.trim();
  const password = document.getElementById("inp-password").value;
  err.classList.remove("show");
  if (!username || !password) {
    showErr(err, "Нэвтрэх нэр болон нууц үгээ оруулна уу");
    return;
  }
  btn.disabled = true;
  btn.textContent = "Нэвтэрч байна...";
  try {
    const data = await api("POST", "/auth/login", { username, password });
    AUTH = {
      token: data.token,
      role: data.role,
      userId: data.userId,
      username,
    };
    sessionStorage.setItem("pharmacy_auth", JSON.stringify(AUTH));
    showApp();
  } catch (e) {
    showErr(err, e.message);
  } finally {
    btn.disabled = false;
    btn.textContent = "Нэвтрэх";
  }
}

function showApp() {
  document.getElementById("login-screen").classList.add("hidden");
  document.getElementById("app").classList.add("visible");
  document.getElementById("sb-username").textContent = AUTH.username || "—";
  document.getElementById("sb-role").textContent = AUTH.role || "—";
  document.getElementById("sb-avatar").textContent = (AUTH.username ||
    "?")[0].toUpperCase();
  loadDashboard();
  loadMedicinesSelect();
}

function logout() {
  AUTH = {};
  sessionStorage.removeItem("pharmacy_auth");
  document.getElementById("app").classList.remove("visible");
  document.getElementById("login-screen").classList.remove("hidden");
}

// ── NAV ─────────────────────────────────────────────────
function nav(page) {
  document
    .querySelectorAll(".page")
    .forEach((p) => p.classList.remove("active"));
  document
    .querySelectorAll(".nav-item")
    .forEach((n) => n.classList.remove("active"));
  document.getElementById("page-" + page).classList.add("active");
  document
    .querySelector(`.nav-item[onclick="nav('${page}')"]`)
    .classList.add("active");
  if (page === "users") loadUsers();
  if (page === "medicines") loadMedicines();
  if (page === "stocks") loadStocks();
  if (page === "consume") {
    loadMedicinesSelect();
    loadConsumeStocks();
  }
  if (page === "reports") initReportDates();
}

async function loadUsers() {
  const tbody = document.getElementById("users-table");
  tbody.innerHTML = `<tr><td colspan="4">Loading...</td></tr>`;

  try {
    const users = await api("GET", "/users");

    tbody.innerHTML = users
      .map(
        (u) => `
      <tr>
        <td>${u.username}</td>
        <td><span class="badge badge-blue">${u.role}</span></td>
        <td>${u.active ? "Active" : "Disabled"}</td>
        <td>
          <button class="btn btn-danger btn-sm"
            onclick="deleteUser('${u.id}', '${u.username}')">
            Disable
          </button>
        </td>
      </tr>
    `,
      )
      .join("");
  } catch (e) {
    tbody.innerHTML = `<tr><td colspan="4">${e.message}</td></tr>`;
  }
}
// ── DASHBOARD ───────────────────────────────────────────
async function loadDashboard() {
  try {
    const [meds, stocks] = await Promise.all([
      api("GET", "/medicines"),
      api("GET", "/stocks"),
    ]);
    const medMap = Object.fromEntries(meds.map((m) => [String(m.id), m]));
    const getMed = (s) => s.medicine || medMap[String(s.medicineId)] || null;

    document.getElementById("stat-medicines").textContent = meds.length;
    const low = stocks.filter((s) => s.quantity <= 5 && s.quantity > 0);
    document.getElementById("stat-stocked").textContent = stocks.filter(
      (s) => s.quantity > 0,
    ).length;
    document.getElementById("stat-low").textContent = low.length;
    document.getElementById("stat-total-qty").textContent = stocks
      .reduce((a, s) => a + s.quantity, 0)
      .toLocaleString();

    const tbody = document.getElementById("low-stock-table");
    tbody.innerHTML = low.length
      ? low
          .map((s) => {
            const med = getMed(s);
            return `<tr>
                  <td><b>${med?.name || s.medicineName || "—"}</b></td>
                  <td><span class="badge badge-blue">${med?.unit || "—"}</span></td>
                  <td><span class="mono" style="color:var(--amber);font-weight:600">${s.quantity}</span></td>
                  <td>${s.location === "pharmacy" ? "Эмийн сан" : "Агуулах"}</td>
                </tr>`;
          })
          .join("")
      : '<tr><td colspan="4"><div class="empty-state"><p>✓ Бүх эмийн нөөц хангалттай байна</p></div></td></tr>';
  } catch (e) {
    console.error("Dashboard load error:", e);
  }
}

// ── MEDICINES ───────────────────────────────────────────
async function loadMedicines() {
  const tbody = document.getElementById("medicines-table");
  tbody.innerHTML =
    '<tr><td colspan="6"><div class="empty-state"><div class="loading"><div class="spinner"></div>Ачааллаж байна...</div></div></td></tr>';
  try {
    allMedicines = await api("GET", "/medicines");
    const stocks = await api("GET", "/stocks").catch(() => []);
    renderMedicines(allMedicines, stocks);
  } catch (e) {
    tbody.innerHTML = `<tr><td colspan="6"><div class="empty-state"><p style="color:var(--red)">${e.message}</p></div></td></tr>`;
  }
}

function renderMedicines(list, stocks = []) {
  const tbody = document.getElementById("medicines-table");
  if (!list.length) {
    tbody.innerHTML =
      '<tr><td colspan="6"><div class="empty-state"><p>Эм олдсонгүй</p></div></td></tr>';
    return;
  }
  tbody.innerHTML = list
    .map((m, i) => {
      const s = stocks.find((x) => (x.medicine?.id ?? x.medicineId) == m.id);
      const qty = s?.quantity ?? "—";
      const badgeClass =
        typeof qty === "number"
          ? qty <= 0
            ? "badge-red"
            : qty <= 5
              ? "badge-amber"
              : "badge-green"
          : "badge-blue";
      const isAdmin = AUTH.role === "ADMIN";
      return `<tr>
            <td class="mono" style="color:var(--text3)">${i + 1}</td>
            <td><b>${m.name}</b></td>
            <td><span class="badge badge-blue">${m.unit}</span></td>
            <td class="mono">${m.price ? Number(m.price).toLocaleString() + " ₮" : "—"}</td>
            <td><span class="badge ${badgeClass}">${qty}</span></td>
            <td>
              <div class="row-actions">
                <button class="icon-btn icon-btn-edit" onclick="openEditMedicine('${m.id}')" title="Засах">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 00-2 2v14a2 2 0 002 2h14a2 2 0 002-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 013 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                </button>
                ${
                  isAdmin
                    ? `<button class="icon-btn icon-btn-delete" onclick="confirmDeleteMedicine('${m.id}','${m.name.replace(/'/g, "\\'")}'')" title="Устгах">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/></svg>
                </button>`
                    : ""
                }
              </div>
            </td>
          </tr>`;
    })
    .join("");
}

function filterMedicines() {
  const q = document.getElementById("medicine-search").value.toLowerCase();
  renderMedicines(allMedicines.filter((m) => m.name.toLowerCase().includes(q)));
}

function openAddMedicine() {
  document.getElementById("medicine-modal-title").textContent =
    "Шинэ эм бүртгэх";
  document.getElementById("med-submit-btn").textContent = "Бүртгэх";
  document.getElementById("med-edit-id").value = "";
  document.getElementById("med-name").value = "";
  document.getElementById("med-unit").value = "ш";
  document.getElementById("med-price").value = "";
  document.getElementById("add-med-error").classList.remove("show");
  openModal("modal-add-medicine");
}

function openEditMedicine(id) {
  const m = allMedicines.find((x) => x.id === id);
  if (!m) return;
  document.getElementById("medicine-modal-title").textContent = "Эм засах";
  document.getElementById("med-submit-btn").textContent = "Хадгалах";
  document.getElementById("med-edit-id").value = m.id;
  document.getElementById("med-name").value = m.name;
  document.getElementById("med-unit").value = m.unit;
  document.getElementById("med-price").value = m.price || "";
  document.getElementById("add-med-error").classList.remove("show");
  openModal("modal-add-medicine");
}

async function submitMedicine() {
  const err = document.getElementById("add-med-error");
  err.classList.remove("show");
  const editId = document.getElementById("med-edit-id").value;
  const name = document.getElementById("med-name").value.trim();
  const unit = document.getElementById("med-unit").value;
  const price = document.getElementById("med-price").value;
  if (!name) {
    showErr(err, "Эмийн нэр оруулна уу");
    return;
  }
  try {
    const body = { name, unit, price: price ? parseFloat(price) : null };
    if (editId) {
      await api("PUT", `/medicines/${editId}`, body);
    } else {
      await api("POST", "/medicines", body);
    }
    closeModal("modal-add-medicine");
    loadMedicines();
    loadMedicinesSelect();
    loadDashboard();
  } catch (e) {
    showErr(err, e.message);
  }
}

function confirmDeleteMedicine(id, name) {
  document.getElementById("confirm-title").textContent = `"${name}" устгах уу?`;
  document.getElementById("confirm-msg").textContent =
    "Устгасны дараа мэдээллийг сэргээх боломжгүй. Нөөцийн бүртгэлтэй холбоотой бол алдаа гарч болно.";
  document.getElementById("confirm-ok-btn").onclick = () => deleteMedicine(id);
  openModal("modal-confirm");
}

async function deleteMedicine(id) {
  try {
    await api("DELETE", `/medicines/${id}`);
    closeModal("modal-confirm");
    loadMedicines();
    loadMedicinesSelect();
    loadDashboard();
  } catch (e) {
    closeModal("modal-confirm");
    alert("Устгахад алдаа гарлаа: " + e.message);
  }
}

async function deleteUser(id, name) {
  if (!confirm(`"${name}" хэрэглэгчийг disable хийх үү?`)) return;

  try {
    await api("DELETE", `/users/${id}`);
    loadUsers();
  } catch (e) {
    alert(e.message);
  }
}

async function changePassword(userId, newPassword) {
  try {
    await api("PUT", `/users/${userId}/change-password`, {
      oldPassword: "",
      newPassword: newPassword,
    });

    alert("Password changed");
  } catch (e) {
    alert(e.message);
  }
}

// ── STOCKS ──────────────────────────────────────────────
async function loadMedicinesSelect() {
  try {
    const meds = await api("GET", "/medicines");
    allMedicines = meds;
    ["consume-medicine", "receive-medicine"].forEach((id) => {
      const sel = document.getElementById(id);
      if (!sel) return;
      sel.innerHTML =
        '<option value="">— Эм сонгоно уу —</option>' +
        meds
          .map((m) => `<option value="${m.id}">${m.name} (${m.unit})</option>`)
          .join("");
    });
  } catch (e) {
    console.error("Medicine select load error:", e);
  }
}

async function loadStocks() {
  const tbody = document.getElementById("stocks-table");
  tbody.innerHTML =
    '<tr><td colspan="6"><div class="empty-state"><div class="loading"><div class="spinner"></div>Ачааллаж байна...</div></div></td></tr>';
  try {
    const [stocks, meds] = await Promise.all([
      api("GET", "/stocks"),
      api("GET", "/medicines").catch(() => []),
    ]);
    const medMap = Object.fromEntries(meds.map((m) => [String(m.id), m]));
    const getMed = (s) => s.medicine || medMap[String(s.medicineId)] || null;

    const low = stocks.filter((s) => s.quantity <= 5 && s.quantity > 0);
    const warn = document.getElementById("low-stock-warn");
    if (low.length > 0) {
      warn.style.display = "flex";
      document.getElementById("low-stock-count").textContent = low.length;
    } else {
      warn.style.display = "none";
    }

    if (!stocks.length) {
      tbody.innerHTML =
        '<tr><td colspan="6"><div class="empty-state"><p>Нөөцийн мэдээлэл байхгүй</p></div></td></tr>';
      return;
    }
    tbody.innerHTML = stocks
      .map((s, i) => {
        const med = getMed(s);
        return `<tr>
              <td class="mono" style="color:var(--text3)">${i + 1}</td>
              <td><b>${med?.name || s.medicineName || "—"}</b></td>
              <td><span class="badge badge-blue">${med?.unit || "—"}</span></td>
              <td><b style="font-size:15px;color:${s.quantity <= 5 ? "var(--amber)" : s.quantity === 0 ? "var(--red)" : "var(--green)"}">${s.quantity}</b></td>
              <td>${s.location === "pharmacy" ? "Эмийн сан" : "Агуулах"}</td>
              <td class="mono" style="color:var(--text3);font-size:12px">${s.updatedAt ? new Date(s.updatedAt).toLocaleDateString("mn-MN") : "—"}</td>
            </tr>`;
      })
      .join("");
  } catch (e) {
    tbody.innerHTML = `<tr><td colspan="6"><div class="empty-state"><p style="color:var(--red)">${e.message}</p></div></td></tr>`;
  }
}

async function submitReceive() {
  const err = document.getElementById("receive-error");
  err.classList.remove("show");
  const medicineId = document.getElementById("receive-medicine").value;
  const quantity = parseInt(document.getElementById("receive-qty").value);
  const location = document.getElementById("receive-location").value;
  const note = document.getElementById("receive-note").value;
  if (!medicineId) {
    showErr(err, "Эм сонгоно уу");
    return;
  }
  if (!quantity || quantity < 1) {
    showErr(err, "Тоо 1-ээс их байх ёстой");
    return;
  }
  try {
    await api("POST", "/stocks/receive", {
      medicineId,
      quantity,
      location,
      note,
    });
    closeModal("modal-receive");
    document.getElementById("receive-qty").value = 1;
    document.getElementById("receive-note").value = "";
    loadStocks();
    loadDashboard();
  } catch (e) {
    showErr(err, e.message);
  }
}

// ── CONSUME ─────────────────────────────────────────────
document.addEventListener("DOMContentLoaded", () => {
  document
    .getElementById("consume-medicine")
    ?.addEventListener("change", updateConsumeStock);
});

async function updateConsumeStock() {
  const id = document.getElementById("consume-medicine").value;
  const disp = document.getElementById("consume-stock-display");
  if (!id) {
    disp.value = "—";
    return;
  }
  try {
    const stocks = await api("GET", "/stocks");
    const s = stocks.find((x) => (x.medicine?.id ?? x.medicineId) == id);
    disp.value = s ? s.quantity + " " + (s.medicine?.unit || "") : "0";
  } catch (e) {
    disp.value = "—";
  }
}

async function loadConsumeStocks() {
  const tbody = document.getElementById("consume-stocks-table");
  try {
    const [stocks, meds] = await Promise.all([
      api("GET", "/stocks"),
      api("GET", "/medicines").catch(() => []),
    ]);
    const medMap = Object.fromEntries(meds.map((m) => [String(m.id), m]));
    const getMed = (s) => s.medicine || medMap[String(s.medicineId)] || null;

    if (!stocks.length) {
      tbody.innerHTML =
        '<tr><td colspan="3"><div class="empty-state"><p>Нөөц байхгүй</p></div></td></tr>';
      return;
    }
    tbody.innerHTML = stocks
      .map((s) => {
        const med = getMed(s);
        return `<tr>
              <td>${med?.name || s.medicineName || "—"}</td>
              <td><b style="color:${s.quantity <= 5 ? "var(--amber)" : s.quantity === 0 ? "var(--red)" : "var(--green)"}">${s.quantity}</b> ${med?.unit || ""}</td>
              <td>${s.location === "pharmacy" ? "Эмийн сан" : "Агуулах"}</td>
            </tr>`;
      })
      .join("");
  } catch (e) {
    console.error("Consume stocks error:", e);
  }
}

async function submitConsume() {
  const succ = document.getElementById("consume-success");
  const err = document.getElementById("consume-error");
  succ.classList.remove("show");
  err.classList.remove("show");
  const medicineId = document.getElementById("consume-medicine").value;
  const quantity = parseInt(document.getElementById("consume-qty").value);
  const treatmentId =
    document.getElementById("consume-treatment").value.trim() || null;
  const note = document.getElementById("consume-note").value;
  if (!medicineId) {
    showErr(err, "Эм сонгоно уу");
    return;
  }
  if (!quantity || quantity < 1) {
    showErr(err, "Тоо 1-ээс их байх ёстой");
    return;
  }
  try {
    await api("POST", "/stocks/consume", {
      medicineId,
      quantity,
      treatmentId,
      note,
    });
    succ.classList.add("show");
    document.getElementById("consume-qty").value = 1;
    document.getElementById("consume-treatment").value = "";
    document.getElementById("consume-note").value = "";
    document.getElementById("consume-stock-display").value = "—";
    document.getElementById("consume-medicine").value = "";
    loadConsumeStocks();
    loadDashboard();
    setTimeout(() => succ.classList.remove("show"), 3000);
  } catch (e) {
    showErr(err, e.message);
  }
}

// ── REPORTS ─────────────────────────────────────────────
function initReportDates() {
  const to = new Date();
  const from = new Date();
  from.setMonth(from.getMonth() - 1);
  document.getElementById("report-from").value = from
    .toISOString()
    .split("T")[0];
  document.getElementById("report-to").value = to.toISOString().split("T")[0];
}

async function loadReport() {
  const from = document.getElementById("report-from").value;
  const to = document.getElementById("report-to").value;
  const err = document.getElementById("report-error");
  const loading = document.getElementById("report-loading");
  err.classList.remove("show");
  if (!from || !to) {
    showErr(err, "Огноо сонгоно уу");
    return;
  }
  loading.style.display = "flex";
  const tbody = document.getElementById("report-table");
  try {
    const data = await api("GET", `/reports/summary?from=${from}&to=${to}`);
    loading.style.display = "none";
    if (!data.length) {
      tbody.innerHTML =
        '<tr><td colspan="5"><div class="empty-state"><p>Энэ хугацаанд зарцуулалт байхгүй байна</p></div></td></tr>';
      return;
    }
    tbody.innerHTML = data
      .map(
        (r, i) => `<tr>
            <td class="mono" style="color:var(--text3)">${i + 1}</td>
            <td><b>${r.medicineName}</b></td>
            <td class="mono"><b>${Number(r.totalQuantity).toLocaleString()}</b></td>
            <td class="mono">${Number(r.transactionCount).toLocaleString()}</td>
          </tr>`,
      )
      .join("");
  } catch (e) {
    loading.style.display = "none";
    showErr(err, e.message);
  }
}

// Blob-ийг зөв нэртэйгээр татаж авах туслах функц
function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

async function exportReport() {
  const from = document.getElementById("report-from").value;
  const to = document.getElementById("report-to").value;
  const err = document.getElementById("report-error");
  err.classList.remove("show");
  if (!from || !to) {
    showErr(err, "Огноо сонгоно уу");
    return;
  }
  try {
    const { blob, name } = await apiBlob(
      `/reports/export/excel?from=${from}&to=${to}`,
      "report.xlsx",
    );
    // XLSX MIME баталгаажуулалт: сервер буруу content-type илгээсэн ч зөв нээгдэнэ
    const xlsxMime =
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    const fixedBlob = new Blob([blob], { type: xlsxMime });
    downloadBlob(fixedBlob, name);
  } catch (e) {
    showErr(err, e.message);
  }
}

async function exportPdf() {
  const from = document.getElementById("report-from").value;
  const to = document.getElementById("report-to").value;
  const err = document.getElementById("report-error");
  err.classList.remove("show");
  if (!from || !to) {
    showErr(err, "Огноо сонгоно уу");
    return;
  }
  try {
    const { blob, name } = await apiBlob(
      `/reports/export/pdf?from=${from}&to=${to}`,
      "report.pdf",
    );
    // PDF MIME баталгаажуулалт
    const fixedBlob = new Blob([blob], { type: "application/pdf" });
    downloadBlob(fixedBlob, name);
  } catch (e) {
    showErr(err, e.message);
  }
}

// ── MODAL HELPERS ────────────────────────────────────────
function openUserModal() {
  document.getElementById("user-modal-overlay").style.display = "flex";
}

function closeUserModal() {
  document.getElementById("user-modal-overlay").style.display = "none";

  // clear inputs
  document.getElementById("new-username").value = "";
  document.getElementById("new-password").value = "";
  document.getElementById("new-role").value = "NURSE";

  document.getElementById("user-add-error").classList.remove("show");
}

async function submitUser() {
  const err = document.getElementById("user-add-error");

  const username = document.getElementById("new-username").value.trim();
  const password = document.getElementById("new-password").value;
  const fullName = document.getElementById("new-fullname").value.trim();
  const email = document.getElementById("new-email").value.trim();
  const role = document.getElementById("new-role").value;

  err.classList.remove("show");

  if (!username || !password || !fullName || !email || !role) {
    showErr(err, "Бүх талбарыг бөглөнө үү");
    return;
  }

  const payload = {
    username,
    password,
    role,
    fullName,
    email,
  };

  try {
    const btn = document.querySelector("#user-modal-overlay .btn-accent");
    btn.disabled = true;
    btn.textContent = "Хадгалж байна...";

    await api("POST", "/users/register", payload);

    closeUserModal();
    loadUsers();
  } catch (e) {
    showErr(err, e.message);
  } finally {
    const btn = document.querySelector("#user-modal-overlay .btn-accent");
    btn.disabled = false;
    btn.textContent = "Хадгалах";
  }
}

function openModal(id) {
  document.getElementById(id).classList.add("open");
  if (id === "modal-receive") loadMedicinesSelect();
}
function closeModal(id) {
  document.getElementById(id).classList.remove("open");
}
function closeModalOutside(e, el) {
  if (e.target === el) el.classList.remove("open");
}
function showErr(el, msg) {
  el.textContent = msg;
  el.classList.add("show");
}

// consume-medicine change listener (DOMContentLoaded-аас гадна шууд бүртгэх)
document
  .getElementById("consume-medicine")
  ?.addEventListener("change", updateConsumeStock);
