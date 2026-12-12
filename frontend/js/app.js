const API_HOST = window.location.hostname || "localhost";
const API_BASE = `http://${API_HOST}:8000`;
const ACCOUNT_API_BASE = `http://${API_HOST}:8081`;
document.documentElement.dataset.theme = localStorage.getItem("writelikeme-theme") || "dark";
const canvas = document.getElementById("outputCanvas");
const textArea = document.getElementById("assignmentText");
const sampleInput = document.getElementById("sampleInput");
const samplePreview = document.getElementById("samplePreview");
const samplePlaceholder = document.getElementById("samplePlaceholder");
let generatedPdfUrl = "";

if (textArea) {
  const count = document.getElementById("charCount");
  if (count) count.textContent = textArea.value.length;
}

function setUploadPreview(input, image, placeholder, status, kind) {
  if (!input) return;
  input.addEventListener("change", async () => {
    const file = input.files[0];
    if (!file) return;
    if (image && file.type.startsWith("image/")) {
      image.src = URL.createObjectURL(file);
      image.hidden = false;
      if (placeholder) placeholder.hidden = true;
    } else if (placeholder) {
      placeholder.textContent = file.name;
    }

    if (!kind || !status) return;
    status.textContent = "Uploading " + file.name + "…";
    const body = new FormData();
    body.append("file", file);
    try {
      const response = await fetch(`${API_BASE}/api/uploads/${kind}`, { method: "POST", body });
      const result = await response.json();
      if (!response.ok) throw new Error(result.error || `Upload failed (${response.status}).`);
      if (result.layout) {
        const layout = result.layout;
        const values = {
          areaLeft: Math.round(layout.writingArea.left / layout.width * 100),
          areaTop: Math.round(layout.writingArea.top / layout.height * 100),
          areaRight: Math.round(layout.writingArea.right / layout.width * 100),
          areaBottom: Math.round(layout.writingArea.bottom / layout.height * 100),
        };
        Object.entries(values).forEach(([id, value]) => {
          const control = document.getElementById(id);
          if (control) {
            control.value = value;
            control.dispatchEvent(new Event("input", { bubbles: true }));
          }
        });
        status.textContent = "Uploaded. The area estimate is approximate; review the controls.";
      } else {
        status.textContent = `Uploaded: ${result.name}`;
      }
    } catch (error) {
      status.textContent = `Local preview only; upload service unavailable: ${error.message}`;
    }
  });
}

setUploadPreview(
  sampleInput,
  samplePreview,
  samplePlaceholder,
  document.getElementById("sampleStatus"),
  "handwriting",
);
setUploadPreview(
  document.getElementById("assignmentSample"),
  document.getElementById("assignmentSamplePreview"),
  document.getElementById("assignmentSamplePlaceholder"),
  document.querySelector(".assignment-card .ready"),
  "handwriting",
);
setUploadPreview(
  document.getElementById("collegeUpload"),
  document.getElementById("collegePreview"),
  document.getElementById("collegePlaceholder"),
  document.querySelectorAll(".assignment-card .ready")[1],
  "college-pages",
);
setUploadPreview(
  document.getElementById("profileUpload"),
  document.getElementById("profilePreview"),
  document.getElementById("profilePlaceholder"),
  document.getElementById("profileStatus"),
  "handwriting",
);
setUploadPreview(
  document.getElementById("templateUpload"),
  document.getElementById("templatePreview"),
  document.getElementById("templatePlaceholder"),
  document.getElementById("templateStatus"),
  "college-pages",
);

document.getElementById("chooseSample")?.addEventListener("click", () => sampleInput?.click());
document.getElementById("viewSample")?.addEventListener("click", () => document.getElementById("assignmentSample")?.click());
document.getElementById("uploadCollege")?.addEventListener("click", () => document.getElementById("collegeUpload")?.click());
document.getElementById("profileChoose")?.addEventListener("click", () => document.getElementById("profileUpload")?.click());
document.getElementById("templateChoose")?.addEventListener("click", () => document.getElementById("templateUpload")?.click());

function drawRuledPaper(ctx, width, height, withMargin = false) {
  ctx.fillStyle = "#fff";
  ctx.fillRect(0, 0, width, height);
  ctx.lineWidth = 1;
  ctx.strokeStyle = "#d7e1eb";
  for (let y = 58; y < height; y += 42) {
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(width, y);
    ctx.stroke();
  }
  if (withMargin) {
    ctx.strokeStyle = "#ffb3b3";
    ctx.beginPath();
    ctx.moveTo(72, 0);
    ctx.lineTo(72, height);
    ctx.stroke();
  }
}

function drawHandwriting(ctx, text, width, startX, startY, lineHeight) {
  ctx.fillStyle = "#16479a";
  ctx.font = "26px 'Comic Sans MS', 'Segoe Print', cursive";
  ctx.textBaseline = "alphabetic";
  const paragraphs = text.split(/\n/);
  let y = startY;
  for (const paragraph of paragraphs) {
    const words = paragraph.split(/\s+/).filter(Boolean);
    let line = "";
    for (const word of words) {
      const candidate = line ? `${line} ${word}` : word;
      if (line && ctx.measureText(candidate).width > width) {
        ctx.fillText(line, startX, y);
        line = word;
        y += lineHeight;
      } else {
        line = candidate;
      }
    }
    if (line) ctx.fillText(line, startX, y);
    y += lineHeight;
  }
}

function drawSignature(ctx, width, height) {
  ctx.fillStyle = "#2358a8";
  ctx.font = "italic 22px 'Comic Sans MS', cursive";
  ctx.fillText("WriteLikeMe AI", width - 210, height - 34);
}

function selectedStyle(name, fallback) {
  return document.querySelector(`input[name="${name}"]:checked`)?.value || fallback;
}

function drawMainPreview() {
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  const style = selectedStyle("style", "ruled");
  drawRuledPaper(ctx, canvas.width, canvas.height, style !== "plain");
  if (style === "plain") {
    ctx.fillStyle = "#fff";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
  }
  drawHandwriting(ctx, textArea?.value || "", canvas.width - 150, style === "margins" ? 100 : 78, 92, 48);
  drawSignature(ctx, canvas.width, canvas.height);
}

function savePreview(canvasElement, notice, url = "") {
  if (!canvasElement) return;
  sessionStorage.setItem("writelikeme-preview", canvasElement.toDataURL("image/png"));
  sessionStorage.setItem("writelikeme-notice", notice);
  sessionStorage.setItem("writelikeme-pdf", url);
}

function showStatus(message, selector) {
  const status = document.querySelector(selector);
  if (status) status.textContent = message;
}

async function generateFromEngine(text, style, targetCanvas, statusSelector) {
  if (!text.trim()) {
    showStatus("Enter assignment text before generating.", statusSelector);
    return false;
  }
  try {
    const response = await fetch(`${API_BASE}/api/generate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        text,
        pageStyle: style,
        writingArea: style === "college" ? JSON.parse(sessionStorage.getItem("writelikeme-area") || "null") : null,
      }),
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error || `Generation failed (${response.status}).`);
    const image = new Image();
    image.crossOrigin = "anonymous";
    image.onload = () => {
      const context = targetCanvas.getContext("2d");
      context.clearRect(0, 0, targetCanvas.width, targetCanvas.height);
      context.drawImage(image, 0, 0, targetCanvas.width, targetCanvas.height);
      generatedPdfUrl = `${API_BASE}${result.pdfUrl}`;
      savePreview(targetCanvas, result.notice, generatedPdfUrl);
      showStatus(`${result.notice} (${result.pageCount} page)`, statusSelector);
    };
    image.onerror = () => showStatus("Generated image could not be loaded; use the local preview.", statusSelector);
    image.src = `${API_BASE}${result.previewUrl}`;
    return true;
  } catch (error) {
    showStatus(`AI service unavailable; showing the local preview instead. ${error.message}`, statusSelector);
    return false;
  }
}

if (canvas) {
  drawMainPreview();
  document.getElementById("generateBtn")?.addEventListener("click", async () => {
    drawMainPreview();
    savePreview(canvas, "Local font-based preview. Start the AI engine for PNG/PDF generation.");
    await generateFromEngine(
      textArea?.value || "",
      selectedStyle("style", "ruled"),
      canvas,
      ".output-footer",
    );
  });
}
textArea?.addEventListener("input", drawMainPreview);
document.querySelectorAll('input[name="style"]').forEach((input) => input.addEventListener("change", drawMainPreview));

function downloadCanvas(targetCanvas, filename) {
  if (!targetCanvas) return;
  const link = document.createElement("a");
  link.download = filename;
  link.href = targetCanvas.toDataURL("image/png");
  link.click();
}

function printCanvas(targetCanvas) {
  if (!targetCanvas) return;
  const popup = window.open("", "_blank");
  if (!popup) {
    showStatus("Allow pop-ups to print or save this page as PDF.", ".output-footer");
    return;
  }
  popup.document.write(`<html><head><title>WriteLikeMe assignment</title></head><body style="margin:0"><img src="${targetCanvas.toDataURL("image/png")}" style="width:100%;"></body></html>`);
  popup.document.close();
  popup.focus();
  popup.print();
}

function downloadPdf(targetCanvas) {
  const url = generatedPdfUrl || sessionStorage.getItem("writelikeme-pdf");
  if (url) {
    const link = document.createElement("a");
    link.href = url;
    link.download = "writelikeme-assignment.pdf";
    link.target = "_blank";
    link.click();
    return;
  }
  printCanvas(targetCanvas);
}

document.getElementById("downloadPng")?.addEventListener("click", () => downloadCanvas(canvas, "handwritten-page.png"));
document.getElementById("downloadPdf")?.addEventListener("click", () => downloadPdf(canvas));
document.getElementById("assignmentDownload")?.addEventListener("click", () => downloadPdf(document.getElementById("writingPreviewCanvas")));
document.getElementById("assignmentPreviewPdf")?.addEventListener("click", () => downloadPdf(document.getElementById("writingPreviewCanvas")));

function drawCollegePreview() {
  const left = document.getElementById("collegePreviewCanvas");
  const right = document.getElementById("writingPreviewCanvas");
  if (!left || !right) return;
  const leftContext = left.getContext("2d");
  leftContext.fillStyle = "#fff";
  leftContext.fillRect(0, 0, left.width, left.height);
  leftContext.fillStyle = "#18304d";
  leftContext.strokeStyle = "#8094ae";
  leftContext.lineWidth = 1;
  leftContext.font = "22px Georgia";
  leftContext.textAlign = "center";
  leftContext.fillText("SISTec-GN", 380, 64);
  leftContext.font = "12px Arial";
  leftContext.fillText("Sagar Group of Institutions", 380, 82);
  leftContext.beginPath();
  leftContext.arc(100, 58, 28, 0, Math.PI * 2);
  leftContext.stroke();
  leftContext.beginPath();
  leftContext.arc(660, 58, 28, 0, Math.PI * 2);
  leftContext.stroke();
  leftContext.textAlign = "left";
  leftContext.font = "13px Arial";
  [["Student Name", "Enrollment No."], ["Subject", "Semester"], ["Assignment No.", "Date"]].forEach((row, index) => {
    const y = 125 + index * 38;
    leftContext.fillText(`${row[0]} :`, 50, y);
    leftContext.fillText(`${row[1]} :`, 400, y);
  });
  leftContext.fillStyle = "#174b94";
  leftContext.fillRect(45, 245, 670, 30);
  leftContext.fillStyle = "#fff";
  leftContext.textAlign = "center";
  leftContext.font = "bold 16px Arial";
  leftContext.fillText("Assignment", 380, 266);
  leftContext.strokeStyle = "#c9d5e4";
  for (let y = 300; y < 500; y += 28) {
    leftContext.beginPath();
    leftContext.moveTo(45, y);
    leftContext.lineTo(715, y);
    leftContext.stroke();
  }

  const rightContext = right.getContext("2d");
  drawRuledPaper(rightContext, right.width, right.height, true);
  drawHandwriting(rightContext, document.getElementById("collegeText")?.value || "", right.width - 150, 100, 75, 38);
  drawSignature(rightContext, right.width, right.height);
}

const collegeText = document.getElementById("collegeText");
collegeText?.addEventListener("input", () => {
  const count = document.getElementById("charCount");
  if (count) count.textContent = collegeText.value.length;
});
document.getElementById("collegeGenerate")?.addEventListener("click", async () => {
  drawCollegePreview();
  const target = document.getElementById("writingPreviewCanvas");
  savePreview(target, "Local college-page preview. Start the AI engine for PNG/PDF generation.");
  await generateFromEngine(
    collegeText?.value || "",
    selectedStyle("assignmentStyle", "ruled"),
    target,
    ".layout-status",
  );
});
document.querySelectorAll('input[name="assignmentStyle"]').forEach((input) => input.addEventListener("change", drawCollegePreview));
drawCollegePreview();

document.querySelectorAll(".area-controls input[type=range]").forEach((input) => {
  const output = document.getElementById(`${input.id}Value`);
  const update = () => {
    if (output) output.value = `${input.value}%`;
    const area = {};
    document.querySelectorAll(".area-controls input[type=range]").forEach((control) => {
      area[control.id.replace("area", "").toLowerCase()] = Number(control.value);
    });
    sessionStorage.setItem("writelikeme-area", JSON.stringify(area));
    const overlay = document.getElementById("areaOverlay");
    if (overlay) {
      overlay.style.left = `${area.left}%`;
      overlay.style.top = `${area.top}%`;
      overlay.style.width = `${area.right - area.left}%`;
      overlay.style.height = `${area.bottom - area.top}%`;
    }
  };
  input.addEventListener("input", update);
  update();
});

const savedPreview = document.getElementById("savedPreview");
const previewNotice = document.getElementById("previewNotice");
if (savedPreview) {
  const data = sessionStorage.getItem("writelikeme-preview");
  if (data) {
    savedPreview.src = data;
    savedPreview.hidden = false;
    canvas.hidden = true;
    if (previewNotice) previewNotice.textContent = sessionStorage.getItem("writelikeme-notice") || "Preview ready.";
  } else {
    drawMainPreview();
    if (previewNotice) previewNotice.textContent = "No generated page in this browser session yet. Go to the dashboard and generate one.";
  }
}

async function accountRequest(path, options = {}) {
  const isFormUpload = options.body instanceof FormData;
  const hasJsonBody = options.body !== undefined && !isFormUpload;
  const response = await fetch(`${ACCOUNT_API_BASE}${path}`, {
    ...options,
    credentials: "include",
    headers: {
      ...(hasJsonBody ? { "Content-Type": "application/json" } : {}),
      ...(options.headers || {}),
    },
  });
  const result = response.status === 204 ? null : await response.json();
  if (!response.ok) {
    const error = new Error(result?.error || result?.message || `Account request failed (${response.status}).`);
    error.status = response.status;
    throw error;
  }
  return result;
}

function setAccountDisplay(profile) {
  const name = profile?.name || "Guest";
  document.querySelectorAll(".account-name").forEach((element) => { element.textContent = name; });
  const welcome = document.getElementById("welcomeName");
  if (welcome) welcome.textContent = name;
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join("") || "WL";
  document.querySelectorAll(".account-avatar").forEach((element) => { element.textContent = initials; });
  document.querySelectorAll(".auth-link").forEach((link) => {
    link.textContent = profile ? "↪ Sign out" : "↪ Sign in";
    link.href = profile ? "#signout" : "login.html";
    link.dataset.logout = profile ? "true" : "false";
  });
  const signInLink = document.getElementById("settingsAuthLink");
  if (signInLink) signInLink.hidden = Boolean(profile);
  const logoutButton = document.getElementById("logoutButton");
  if (logoutButton) logoutButton.hidden = !profile;
}

async function loadAccountSummary() {
  try {
    const profile = await accountRequest("/api/auth/me");
    setAccountDisplay(profile);
  } catch (_error) {
    setAccountDisplay(null);
  }
}

function setAuthStatus(message, isError = false) {
  const status = document.getElementById("authStatus");
  if (status) {
    status.textContent = message;
    status.classList.toggle("error-text", isError);
  }
}

function setupAuthenticationPage() {
  const loginForm = document.getElementById("loginForm");
  const signupForm = document.getElementById("signupForm");
  if (!loginForm || !signupForm) return;
  if (loginForm.dataset.handlersAttached === "true") return;
  loginForm.dataset.handlersAttached = "true";

  const showForm = (mode) => {
    const signup = mode === "signup";
    loginForm.hidden = signup;
    signupForm.hidden = !signup;
    document.getElementById("showLogin").classList.toggle("active", !signup);
    document.getElementById("showSignup").classList.toggle("active", signup);
    setAuthStatus(signup ? "Create your account to save your profile." : "Sign in to continue.");
  };
  document.getElementById("showLogin").addEventListener("click", () => showForm("login"));
  document.getElementById("showSignup").addEventListener("click", () => showForm("signup"));

  loginForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const formData = new FormData(loginForm);
    setAuthStatus("Signing you in…");
    try {
      await accountRequest("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ email: formData.get("email"), password: formData.get("password") }),
      });
      location.href = "dashboard.html";
    } catch (error) {
      setAuthStatus(error.message, true);
    }
  });

  signupForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const formData = new FormData(signupForm);
    if (formData.get("password") !== formData.get("confirmPassword")) {
      setAuthStatus("Passwords do not match.", true);
      return;
    }
    setAuthStatus("Creating your account…");
    try {
      await accountRequest("/api/auth/signup", {
        method: "POST",
        body: JSON.stringify({
          name: formData.get("name"),
          email: formData.get("email"),
          phone: formData.get("phone"),
          password: formData.get("password"),
        }),
      });
      location.href = "dashboard.html";
    } catch (error) {
      setAuthStatus(error.message, true);
    }
  });
}

async function setupProfilePage() {
  const form = document.getElementById("profileForm");
  if (!form) return;
  const status = document.getElementById("profileStatus");
  const photoInput = document.getElementById("profilePhotoInput");
  const photo = document.getElementById("profilePhotoPreview");
  const initials = document.getElementById("profileInitials");
  let profile = null;
  try {
    profile = await accountRequest("/api/auth/me");
    setAccountDisplay(profile);
    document.getElementById("profileName").value = profile.name || "";
    document.getElementById("profileEmail").value = profile.email || "";
    document.getElementById("profilePhone").value = profile.phone || "";
    document.getElementById("profileWebsite").value = profile.website || "";
    document.getElementById("profileLinkedIn").value = profile.linkedinUrl || "";
    document.getElementById("profileGithub").value = profile.githubUrl || "";
    initials.textContent = profile.name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join("");
    if (profile.photoUrl) {
      photo.crossOrigin = "use-credentials";
      photo.src = `${ACCOUNT_API_BASE}${profile.photoUrl}`;
      photo.hidden = false;
      initials.hidden = true;
    }
    status.textContent = "Profile loaded.";
  } catch (error) {
    status.textContent = error.status === 401
      ? "You are signed out. Sign in or create an account to view your profile."
      : `Unable to load your profile: ${error.message} Check that the Java API is running.`;
    status.classList.add("error-text");
    form.querySelectorAll("input, button").forEach((control) => { control.disabled = true; });
    return;
  }

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const values = Object.fromEntries(new FormData(form).entries());
    delete values.email;
    status.textContent = "Saving your profile…";
    status.classList.remove("error-text");
    try {
      profile = await accountRequest("/api/profile", { method: "PUT", body: JSON.stringify(values) });
      setAccountDisplay(profile);
      status.textContent = "Profile saved.";
    } catch (error) {
      status.textContent = error.message;
      status.classList.add("error-text");
    }
  });

  photoInput.addEventListener("change", () => {
    const file = photoInput.files[0];
    if (!file) return;
    photo.src = URL.createObjectURL(file);
    photo.hidden = false;
    initials.hidden = true;
  });
  document.getElementById("uploadProfilePhoto").addEventListener("click", async () => {
    const file = photoInput.files[0];
    if (!file) {
      status.textContent = "Choose a PNG or JPG photo first.";
      status.classList.add("error-text");
      return;
    }
    const body = new FormData();
    body.append("file", file);
    status.textContent = "Uploading profile photo…";
    status.classList.remove("error-text");
    try {
      profile = await accountRequest("/api/profile/photo", { method: "POST", body });
      photo.crossOrigin = "use-credentials";
      photo.src = `${ACCOUNT_API_BASE}${profile.photoUrl}?v=${Date.now()}`;
      photo.hidden = false;
      initials.hidden = true;
      status.textContent = "Profile photo uploaded.";
    } catch (error) {
      status.textContent = error.message;
      status.classList.add("error-text");
    }
  });
}

function setupSettingsPage() {
  const status = document.getElementById("themeStatus");
  if (!status || status.dataset.handlersAttached === "true") return;
  status.dataset.handlersAttached = "true";
  document.querySelectorAll("[data-theme-choice]").forEach((button) => {
    const selected = button.dataset.themeChoice === document.documentElement.dataset.theme;
    button.classList.toggle("selected", selected);
    button.addEventListener("click", () => {
      const theme = button.dataset.themeChoice;
      document.documentElement.dataset.theme = theme;
      localStorage.setItem("writelikeme-theme", theme);
      document.querySelectorAll("[data-theme-choice]").forEach((choice) => {
        choice.classList.toggle("selected", choice === button);
      });
      if (status) status.textContent = `${theme === "dark" ? "Dark" : "Light"} mode saved on this browser.`;
    });
  });
}

async function signOut() {
  try {
    await accountRequest("/api/auth/logout", { method: "POST" });
    location.href = "login.html";
  } catch (error) {
    const status = document.getElementById("themeStatus") || document.getElementById("authStatus");
    if (status) {
      status.textContent = error.message;
      status.classList.add("error-text");
    } else {
      location.href = "login.html";
    }
  }
}

document.querySelectorAll(".auth-link").forEach((link) => {
  link.addEventListener("click", (event) => {
    if (link.dataset.logout === "true") {
      event.preventDefault();
      signOut();
    }
  });
});
document.getElementById("logoutButton")?.addEventListener("click", signOut);
function initializeAccountFeatures() {
  if (document.body.dataset.accountFeaturesInitialized === "true") return;
  document.body.dataset.accountFeaturesInitialized = "true";
  loadAccountSummary();
  setupAuthenticationPage();
  setupProfilePage();
  setupSettingsPage();
}
if (document.readyState === "complete") {
  initializeAccountFeatures();
} else {
  window.addEventListener("load", initializeAccountFeatures, { once: true });
}
