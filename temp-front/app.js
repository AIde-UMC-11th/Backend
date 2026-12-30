"use strict";

/** @type {string} */
const BACK = "http://localhost:8080";

/**
 * @param {string} id
 * @returns {HTMLElement}
 */
function element(id) {
  return /** @type {HTMLElement} */ (document.getElementById(id));
}

/**
 * @param {unknown} value
 * @returns {void}
 */
function show(value) {
  element("output").textContent = typeof value === "string" ? value : JSON.stringify(value, null, 2);
}

/** @returns {void} */
function renderStatus() {
  element("status").textContent = localStorage.getItem("accessToken")
    ? "로그인됨: 소셜 버튼을 누르면 연동"
    : "로그아웃 상태: 소셜 버튼을 누르면 로그인/가입";
}

/**
 * @param {{accessToken: string, refreshToken: string}} tokens
 * @returns {void}
 */
function saveTokens(tokens) {
  localStorage.setItem("accessToken", tokens.accessToken);
  localStorage.setItem("refreshToken", tokens.refreshToken);
  renderStatus();
}

/** @returns {void} */
function clearTokens() {
  localStorage.removeItem("accessToken");
  localStorage.removeItem("refreshToken");
  renderStatus();
}

/** @returns {Promise<boolean>} */
async function refreshTokens() {
  /** @type {string | null} */
  const refreshToken = localStorage.getItem("refreshToken");
  if (!refreshToken) {
    return false;
  }
  /** @type {Response} */
  const response = await fetch(`${BACK}/api/auth/refresh`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ refreshToken }),
  });
  if (!response.ok) {
    clearTokens();
    return false;
  }
  saveTokens(await response.json());
  return true;
}

/**
 * back 호출. access token이 있으면 붙이고, 401이면 한 번 갱신한 뒤 다시 보낸다.
 * @param {string} method
 * @param {string} path
 * @param {object} [body]
 * @param {boolean} [retry]
 * @returns {Promise<any>}
 */
async function call(method, path, body, retry = true) {
  /** @type {Record<string, string>} */
  const headers = {};
  /** @type {string | null} */
  const token = localStorage.getItem("accessToken");
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  if (body) {
    headers["Content-Type"] = "application/json";
  }
  /** @type {Response} */
  const response = await fetch(BACK + path, { method, headers, body: body && JSON.stringify(body) });
  if (response.status === 401 && token && retry && (await refreshTokens())) {
    return call(method, path, body, false);
  }
  if (!response.ok) {
    throw new Error(`${method} ${path} 실패: ${response.status}`);
  }
  return response.status === 204 ? null : response.json();
}

/**
 * @param {string} provider
 * @returns {Promise<void>}
 */
async function startLogin(provider) {
  /** @type {{url: string, state: string}} */
  const { url, state } = await call("GET", `/api/auth/${provider}/url`);
  sessionStorage.setItem("state", state);
  location.assign(url);
}

/**
 * 소셜에서 돌아온 값을 back으로 보낸다.
 * @param {string} provider
 * @param {URLSearchParams} query
 * @returns {Promise<void>}
 */
async function finishLogin(provider, query) {
  /** @type {string | null} */
  const expected = sessionStorage.getItem("state");
  sessionStorage.removeItem("state");
  history.replaceState(null, "", "/"); // code가 주소창에 남지 않게 한다
  if (query.get("error")) {
    throw new Error(`소셜 로그인 실패: ${query.get("error")}`);
  }
  if (!expected || query.get("state") !== expected) {
    throw new Error("state가 달라서 중단했습니다");
  }
  saveTokens(await call("POST", `/api/auth/${provider}`, {
    code: query.get("code"),
    state: expected,
    name: query.get("name"), // Apple 첫 로그인 때만 있다
    email: query.get("email"),
  }));
  show(await call("GET", "/api/users/me"));
}

/**
 * @param {() => Promise<void>} action
 * @returns {void}
 */
function run(action) {
  action().catch((/** @type {Error} */ error) => show(error.message));
}

for (const button of /** @type {NodeListOf<HTMLButtonElement>} */ (document.querySelectorAll("button[data-provider]"))) {
  button.addEventListener("click", () => run(() => startLogin(/** @type {string} */ (button.dataset.provider))));
}
element("me").addEventListener("click", () => run(async () => show(await call("GET", "/api/users/me"))));
element("refresh").addEventListener("click", () => run(async () => show((await refreshTokens()) ? "갱신됨" : "갱신 실패")));
element("logout").addEventListener("click", () => run(async () => {
  try {
    await call("POST", "/api/auth/logout");
    show("로그아웃됨");
  } finally {
    clearTokens();
  }
}));

renderStatus();
/** @type {RegExpMatchArray | null} */
const callback = location.pathname.match(/^\/oauth\/(google|kakao|apple)\/callback$/);
if (callback) {
  run(() => finishLogin(callback[1], new URLSearchParams(location.search)));
}
