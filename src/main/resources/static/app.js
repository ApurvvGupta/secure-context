"use strict";

const byId = id => document.getElementById(id);
let session;

function signOut(message = "") {
    clearTimeout(session?.timer);
    session?.controller.abort();
    session = undefined;
    byId("login").reset();
    byId("composer").reset();
    byId("messages").replaceChildren();
    byId("account").textContent = "";
    byId("status").textContent = "";
    byId("loginError").textContent = message;
    byId("chat").hidden = byId("logout").hidden = true;
    byId("signin").hidden = false;
    byId("username").focus();
}

async function request(path, data, current) {
    const headers = { "Accept": "application/json" };
    if (data) headers["Content-Type"] = "application/json";
    if (current.token) headers.Authorization = "Bearer " + current.token;
    const response = await fetch(path, {
        method: data ? "POST" : "GET", headers, body: data ? JSON.stringify(data) : undefined,
        signal: current.controller.signal, cache: "no-store", redirect: "error", credentials: "omit"
    });
    if (!response.ok) throw response.status;
    return response.json();
}

function fail(status, current) {
    if (session !== current) return;
    if (status === 401) {
        signOut(current.token ? "Session expired. Sign in again." : "Check your username and password.");
        return;
    }
    const error = status === 429 ? "Please wait a minute before trying again." :
        status === 400 ? "Check your input and try again." :
        "Service unavailable. Check the server and try again.";
    byId(current.token ? "status" : "loginError").textContent = error;
}

function bubble(label, text, mine) {
    const message = document.createElement("p");
    const author = document.createElement("strong");
    author.textContent = label;
    message.append(author, document.createTextNode(text));
    if (mine) message.className = "mine";
    byId("messages").append(message);
}

function showTurn(question, answer, model) {
    bubble("You", question, true);
    const label = model === "calculation" ? "Calculated" : model === "mock" ? "Assistant · Mock" : "Assistant";
    bubble(label, answer, false);
    const log = byId("messages");
    while (log.childElementCount > 20) log.firstElementChild.remove();
    log.scrollTop = log.scrollHeight;
}

byId("login").addEventListener("submit", async event => {
    event.preventDefault();
    const username = byId("username").value.trim();
    const current = { controller: new AbortController() };
    session = current;
    byId("submit").disabled = true;
    byId("loginError").textContent = "";
    try {
        const login = await request("/api/auth/login", { username, password: byId("password").value }, current);
        if (session !== current) return;
        current.token = login.accessToken;
        current.timer = setTimeout(() => signOut("Session expired. Sign in again."), login.expiresIn * 1000);
        byId("password").value = "";
        byId("account").textContent = username;
        byId("signin").hidden = true;
        byId("chat").hidden = byId("logout").hidden = false;
        byId("send").disabled = true;
        byId("status").textContent = "Loading history…";
        const history = await request("/api/history", null, current);
        if (session !== current) return;
        byId("status").textContent = "";
        history.reverse().forEach(turn => showTurn(turn.question, turn.answer));
        byId("question").focus();
    } catch (error) {
        fail(error, current);
    } finally {
        byId("password").value = "";
        byId("submit").disabled = false;
        if (session === current) byId("send").disabled = false;
    }
});

byId("composer").addEventListener("submit", async event => {
    event.preventDefault();
    const current = session;
    const question = byId("question").value.trim();
    if (!current?.token || !question || byId("send").disabled) return;
    byId("send").disabled = true;
    byId("status").textContent = "Looking up records…";
    try {
        const reply = await request("/api/chat", { question }, current);
        if (session !== current) return;
        showTurn(question, reply.answer, reply.model);
        byId("status").textContent = "";
        if (byId("question").value.trim() === question) byId("question").value = "";
        byId("question").focus();
    } catch (error) {
        fail(error, current);
    } finally {
        if (session === current) byId("send").disabled = false;
    }
});

byId("logout").addEventListener("click", () => signOut());
window.addEventListener("pagehide", () => signOut());
