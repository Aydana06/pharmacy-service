import http from "k6/http";
import { check, sleep } from "k6";
import { Trend, Rate, Counter } from "k6/metrics";

var latMedicines = new Trend("lat_medicines", true);
var latStock = new Trend("lat_stock", true);
var latReports = new Trend("lat_reports", true);
var latReceive = new Trend("lat_receive", true);
var latConsume = new Trend("lat_consume", true);
var latLogin = new Trend("lat_login", true);

var tpMedicines = new Counter("tp_medicines_ok");
var tpStock = new Counter("tp_stock_ok");
var tpReports = new Counter("tp_reports_ok");
var tpReceive = new Counter("tp_receive_ok");
var tpConsume = new Counter("tp_consume_ok");

var errMedicines = new Rate("err_medicines");
var errStock = new Rate("err_stock");
var errReports = new Rate("err_reports");
var errReceive = new Rate("err_receive");
var errConsume = new Rate("err_consume");
var errLogin = new Rate("err_login");

export var options = {
  scenarios: {
    smoke: {
      executor: "constant-vus",
      vus: 2,
      duration: "30s",
      exec: "smokeTest",
      tags: { scenario: "smoke" },
    },
    load_read: {
      executor: "ramping-vus",
      startTime: "35s",
      startVUs: 0,
      stages: [
        { duration: "1m", target: 20 },
        { duration: "2m", target: 20 },
        { duration: "30s", target: 0 },
      ],
      exec: "loadReadTest",
      tags: { scenario: "load_read" },
    },
    // Write: 3 VU — RabbitMQ + stock-service дарамт багасгах
    load_write: {
      executor: "ramping-vus",
      startTime: "35s",
      startVUs: 0,
      stages: [
        { duration: "1m", target: 3 },
        { duration: "2m", target: 3 },
        { duration: "30s", target: 0 },
      ],
      exec: "loadWriteTest",
      tags: { scenario: "load_write" },
    },
    stress_read: {
      executor: "ramping-vus",
      startTime: "4m30s",
      startVUs: 0,
      stages: [
        { duration: "1m", target: 40 },
        { duration: "2m", target: 80 },
        { duration: "1m", target: 0 },
      ],
      exec: "stressReadTest",
      tags: { scenario: "stress_read" },
    },
    // Stress write: 10 VU хязгаар
    stress_write: {
      executor: "ramping-vus",
      startTime: "4m30s",
      startVUs: 0,
      stages: [
        { duration: "1m", target: 5 },
        { duration: "2m", target: 10 },
        { duration: "1m", target: 0 },
      ],
      exec: "stressWriteTest",
      tags: { scenario: "stress_write" },
    },
  },

  thresholds: {
    http_req_duration: ["p(95)<800", "p(99)<3000"],
    http_req_failed: ["rate<0.02"],
    lat_medicines: ["p(95)<600"],
    lat_stock: ["p(95)<600"],
    lat_reports: ["p(95)<1500"],
    lat_receive: ["p(95)<3000"],
    lat_consume: ["p(95)<3000"],
    err_medicines: ["rate<0.01"],
    err_stock: ["rate<0.01"],
    err_reports: ["rate<0.05"],
    err_receive: ["rate<0.05"],
    err_consume: ["rate<0.05"],
    err_login: ["rate<0.01"],
  },
};

var BASE = __ENV.BASE_URL || "http://localhost:8080";
var ADMIN_USER = __ENV.ADMIN_USER || "admin1";
var ADMIN_PASS = __ENV.ADMIN_PASSWORD || "SecureAdm!n456";
var NURSE_USER = __ENV.NURSE_USER || "nurse1";
var NURSE_PASS = __ENV.NURSE_PASSWORD || "StrongPass123!";

var today = new Date();
var todayStr = today.toISOString().split("T")[0];
var oneYearAgo = new Date(today);
oneYearAgo.setFullYear(oneYearAgo.getFullYear() - 1);
oneYearAgo.setDate(oneYearAgo.getDate() + 1); // яг 365 хоног
var REPORT_FROM = oneYearAgo.toISOString().split("T")[0];
var REPORT_TO = todayStr;

export function setup() {
  function doLogin(user, pass) {
    var res = http.post(
      BASE + "/auth/login",
      JSON.stringify({ username: user, password: pass }),
      {
        headers: { "Content-Type": "application/json" },
        tags: { endpoint: "login" },
      },
    );
    latLogin.add(res.timings.duration);
    var ok = check(res, {
      "login 200": function (r) {
        return r.status === 200;
      },
      "has token": function (r) {
        return r.json("token") !== undefined;
      },
    });
    errLogin.add(!ok);
    if (!ok) {
      throw new Error("Login failed: " + user + " status=" + res.status);
    }
    return res.json("token");
  }

  var adminToken = doLogin(ADMIN_USER, ADMIN_PASS);
  var nurseToken = doLogin(NURSE_USER, NURSE_PASS);

  var medsRes = http.get(BASE + "/medicines", {
    headers: { Authorization: "Bearer " + adminToken },
  });
  var medicineId = null;
  if (medsRes.status === 200) {
    var meds = medsRes.json();
    if (meds && meds.length > 0) {
      medicineId = String(meds[0].id);
    }
  }

  // Reports шалгах — 1 жилийн range
  var rRes = http.get(
    BASE + "/reports/summary?from=" + REPORT_FROM + "&to=" + REPORT_TO,
    { headers: { Authorization: "Bearer " + adminToken } },
  );
  console.log(
    "Reports [" + REPORT_FROM + " → " + REPORT_TO + "] status=" + rRes.status,
  );
  console.log("Medicine: id=" + medicineId);

  return {
    adminToken: adminToken,
    nurseToken: nurseToken,
    medicineId: medicineId,
  };
}

function p(token, endpoint) {
  return {
    headers: {
      Authorization: "Bearer " + token,
      "Content-Type": "application/json",
    },
    tags: { endpoint: endpoint },
    timeout: "30s",
  };
}

function getMedicines(token) {
  var res = http.get(BASE + "/medicines", p(token, "medicines"));
  latMedicines.add(res.timings.duration);
  var ok = check(res, {
    "medicines 200": function (r) {
      return r.status === 200;
    },
  });
  errMedicines.add(!ok);
  if (ok) {
    tpMedicines.add(1);
  }
}

function getStock(token) {
  var res = http.get(BASE + "/stocks", p(token, "stock"));
  latStock.add(res.timings.duration);
  var ok = check(res, {
    "stock 200": function (r) {
      return r.status === 200;
    },
  });
  errStock.add(!ok);
  if (ok) {
    tpStock.add(1);
  }
}

function getReports(token) {
  var url = BASE + "/reports/summary?from=" + REPORT_FROM + "&to=" + REPORT_TO;
  var res = http.get(url, p(token, "reports"));
  latReports.add(res.timings.duration);
  var ok = check(res, {
    "reports 2xx": function (r) {
      return r.status >= 200 && r.status < 300;
    },
  });
  errReports.add(!ok);
  if (ok) {
    tpReports.add(1);
  }
}

function receiveStock(token, medicineId) {
  if (!medicineId) {
    return;
  }
  var res = http.post(
    BASE + "/stocks/receive",
    JSON.stringify({
      medicineId: medicineId,
      quantity: 1,
      location: "pharmacy",
      note: "k6 test",
    }),
    p(token, "receive"),
  );
  latReceive.add(res.timings.duration);
  var ok = check(res, {
    "receive 2xx": function (r) {
      return r.status >= 200 && r.status < 300;
    },
  });
  errReceive.add(!ok);
  if (ok) {
    tpReceive.add(1);
  }
}

function consumeStock(token, medicineId) {
  if (!medicineId) {
    return;
  }
  var res = http.post(
    BASE + "/stocks/consume",
    JSON.stringify({
      medicineId: medicineId,
      quantity: 1,
      treatmentId: null,
      note: "k6 test",
    }),
    p(token, "consume"),
  );
  latConsume.add(res.timings.duration);
  var ok = check(res, {
    "consume 2xx": function (r) {
      return r.status >= 200 && r.status < 300;
    },
  });
  errConsume.add(!ok);
  if (ok) {
    tpConsume.add(1);
  }
}

export function smokeTest(data) {
  getMedicines(data.adminToken);
  sleep(0.5);
  getStock(data.adminToken);
  sleep(0.5);
  getReports(data.adminToken);
  sleep(1);
}

export function loadReadTest(data) {
  getMedicines(data.nurseToken);
  sleep(0.3);
  getStock(data.nurseToken);
  sleep(0.3);
  getReports(data.adminToken);
  sleep(1);
}

export function loadWriteTest(data) {
  receiveStock(data.adminToken, data.medicineId);
  sleep(2);
  consumeStock(data.nurseToken, data.medicineId);
  sleep(3);
}

export function stressReadTest(data) {
  getMedicines(data.adminToken);
  sleep(0.2);
  getStock(data.adminToken);
  sleep(0.2);
  getReports(data.adminToken);
  sleep(0.5);
}

export function stressWriteTest(data) {
  receiveStock(data.adminToken, data.medicineId);
  sleep(2);
  consumeStock(data.nurseToken, data.medicineId);
  sleep(3);
}
