/* JobPortal single-page frontend */
(function () {
  "use strict";

  const app = document.getElementById("app");
  const navLinks = document.getElementById("nav-links");
  const navAuth = document.getElementById("nav-auth");
  const toastEl = document.getElementById("toast");

  const TOKEN_KEY = "jp_token";
  const USER_KEY = "jp_user";
  const state = { token: localStorage.getItem(TOKEN_KEY), user: null };
  try {
    state.user = JSON.parse(localStorage.getItem(USER_KEY) || "null");
  } catch (e) {
    state.user = null;
  }

  const jobFilters = { keyword: "", location: "", type: "", page: 0 };
  let toastTimer = null;

  const TYPE_LABELS = {
    FULL_TIME: "Full time",
    PART_TIME: "Part time",
    CONTRACT: "Contract",
    INTERNSHIP: "Internship"
  };

  const STATUS_CLASSES = {
    APPLIED: "badge",
    SHORTLISTED: "badge badge-amber",
    HIRED: "badge badge-green",
    REJECTED: "badge badge-red"
  };

  function esc(value) {
    return String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function fmtDate(iso) {
    if (!iso) return "";
    const date = new Date(iso);
    if (isNaN(date.getTime())) return "";
    return date.toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
  }

  function fmtSalary(min, max) {
    const fmt = (value) => "\u20B9" + Number(value).toLocaleString("en-IN");
    if (min != null && max != null) return fmt(min) + " \u2013 " + fmt(max);
    if (min != null) return "From " + fmt(min);
    if (max != null) return "Up to " + fmt(max);
    return "Salary not disclosed";
  }

  function typeLabel(type) {
    return TYPE_LABELS[type] || type;
  }

  function skillChips(skills) {
    if (!skills) return "";
    return '<div class="chips">' +
      skills.split(",").map((skill) => skill.trim()).filter(Boolean)
        .map((skill) => '<span class="chip">' + esc(skill) + "</span>").join("") +
      "</div>";
  }

  function toast(message, kind) {
    toastEl.textContent = message;
    toastEl.className = "toast show" + (kind ? " " + kind : "");
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      toastEl.className = "toast";
    }, 3200);
  }

  function saveAuth(data) {
    state.token = data.token;
    state.user = data.user;
    localStorage.setItem(TOKEN_KEY, data.token);
    localStorage.setItem(USER_KEY, JSON.stringify(data.user));
  }

  function clearAuth() {
    state.token = null;
    state.user = null;
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }

  async function api(path, options) {
    const opts = options || {};
    const headers = {};
    if (state.token) headers["Authorization"] = "Bearer " + state.token;
    let body;
    if (opts.body && opts.isForm) {
      body = opts.body;
    } else if (opts.body) {
      headers["Content-Type"] = "application/json";
      body = JSON.stringify(opts.body);
    }
    let res;
    try {
      res = await fetch(path, { method: opts.method || "GET", headers: headers, body: body });
    } catch (e) {
      throw new Error("Cannot reach the server. Check your connection and try again.");
    }
    if (res.status === 204) return null;
    let data = null;
    try {
      data = await res.json();
    } catch (e) {
      data = null;
    }
    if (!res.ok) {
      if (res.status === 401 && state.token) {
        clearAuth();
      }
      let message = (data && data.message) || "Request failed. Try again.";
      if (data && data.fieldErrors) {
        const details = Object.values(data.fieldErrors).join(", ");
        if (details) message = details;
      }
      throw new Error(message);
    }
    return data;
  }

  function roleLabel(role) {
    return role === "RECRUITER" ? "Recruiter" : "Candidate";
  }

  /* ---------- Navigation ---------- */

  function renderNav(parts) {
    const section = parts[0] || "jobs";
    const links = [{ href: "#/jobs", label: "Jobs", key: "jobs" }];
    if (state.user && state.user.role === "CANDIDATE") {
      links.push({ href: "#/applications", label: "My applications", key: "applications" });
    }
    if (state.user && state.user.role === "RECRUITER") {
      links.push({ href: "#/recruiter", label: "Dashboard", key: "recruiter" });
    }
    navLinks.innerHTML = links.map((link) =>
      '<a href="' + link.href + '" class="' + (section === link.key ? "active" : "") + '">' +
      esc(link.label) + "</a>"
    ).join("");

    if (state.user) {
      navAuth.innerHTML =
        '<span class="user-chip" title="' + esc(state.user.email) + '">' +
        '<span class="role-dot"></span>' +
        '<span class="user-name">' + esc(state.user.name) + "</span>" +
        '<span class="badge badge-teal">' + roleLabel(state.user.role) + "</span>" +
        "</span>" +
        '<button class="btn btn-ghost btn-sm" id="logout-btn" type="button">Logout</button>';
      const logoutBtn = document.getElementById("logout-btn");
      logoutBtn.addEventListener("click", () => {
        clearAuth();
        toast("You are logged out");
        if (location.hash === "#/jobs") router();
        else location.hash = "#/jobs";
      });
    } else {
      navAuth.innerHTML =
        '<a class="btn btn-ghost btn-sm" href="#/login">Login</a>' +
        '<a class="btn btn-primary btn-sm" href="#/register">Sign up</a>';
    }
  }

  function notAllowed(requiredRole) {
    app.innerHTML =
      '<div class="empty-state">' +
      "<h3>This page is for " + (requiredRole === "RECRUITER" ? "recruiter" : "candidate") + " accounts</h3>" +
      "<p>Login with a " + (requiredRole === "RECRUITER" ? "recruiter" : "candidate") +
      " account to open this page.</p>" +
      '<a class="btn btn-primary" href="#/jobs">Browse jobs</a>' +
      "</div>";
  }

  /* ---------- Jobs list ---------- */

  async function viewJobs() {
    const typeOptions = Object.keys(TYPE_LABELS).map((key) =>
      '<option value="' + key + '"' + (jobFilters.type === key ? " selected" : "") + ">" +
      TYPE_LABELS[key] + "</option>"
    ).join("");

    app.innerHTML =
      '<section class="hero">' +
      "<h1>Find your next developer job</h1>" +
      "<p>Search open roles by skill, company or city. Apply with your resume in one step.</p>" +
      '<form class="search-form" id="search-form">' +
      '<input type="text" name="keyword" placeholder="Role, company or skill (e.g. Spring Boot)" value="' + esc(jobFilters.keyword) + '" aria-label="Keyword" />' +
      '<input type="text" name="location" placeholder="Location (e.g. Pune, Remote)" value="' + esc(jobFilters.location) + '" aria-label="Location" />' +
      '<select name="type" aria-label="Employment type"><option value="">All types</option>' + typeOptions + "</select>" +
      '<button class="btn btn-primary" type="submit">Search</button>' +
      "</form>" +
      "</section>" +
      '<div class="section-head"><h2>Open roles</h2><span id="job-count" class="muted small"></span></div>' +
      '<div id="jobs-grid" class="grid"><div class="loading">Loading jobs...</div></div>' +
      '<div id="jobs-pagination"></div>';

    const form = document.getElementById("search-form");
    form.addEventListener("submit", (event) => {
      event.preventDefault();
      jobFilters.keyword = form.elements.keyword.value.trim();
      jobFilters.location = form.elements.location.value.trim();
      jobFilters.type = form.elements.type.value;
      jobFilters.page = 0;
      loadJobsList();
    });

    await loadJobsList();
  }

  async function loadJobsList() {
    const grid = document.getElementById("jobs-grid");
    const countEl = document.getElementById("job-count");
    const paginationEl = document.getElementById("jobs-pagination");
    grid.innerHTML = '<div class="loading">Loading jobs...</div>';

    const params = new URLSearchParams();
    if (jobFilters.keyword) params.set("keyword", jobFilters.keyword);
    if (jobFilters.location) params.set("location", jobFilters.location);
    if (jobFilters.type) params.set("type", jobFilters.type);
    params.set("page", String(jobFilters.page));
    params.set("size", "9");

    let data;
    try {
      data = await api("/api/jobs?" + params.toString());
    } catch (err) {
      grid.innerHTML = '<div class="empty-state"><h3>Could not load jobs</h3><p>' + esc(err.message) + "</p></div>";
      countEl.textContent = "";
      paginationEl.innerHTML = "";
      return;
    }

    countEl.textContent = data.totalElements + (data.totalElements === 1 ? " job found" : " jobs found");

    if (!data.content.length) {
      grid.innerHTML =
        '<div class="empty-state" style="grid-column: 1 / -1">' +
        "<h3>No jobs match your search</h3>" +
        "<p>Try a different keyword, location or employment type.</p>" +
        "</div>";
    } else {
      grid.innerHTML = data.content.map((job) =>
        '<article class="card job-card">' +
        "<div>" +
        '<span class="badge badge-teal">' + esc(typeLabel(job.employmentType)) + "</span>" +
        "</div>" +
        "<h3>" + esc(job.title) + "</h3>" +
        '<div class="company">' + esc(job.company) + "</div>" +
        '<div class="meta-row">' +
        "<span>" + esc(job.location) + "</span>" +
        "<span>Posted " + esc(fmtDate(job.createdAt)) + "</span>" +
        "</div>" +
        (job.skills ? skillChips(job.skills) : "") +
        '<div class="card-foot">' +
        '<span class="salary">' + esc(fmtSalary(job.salaryMin, job.salaryMax)) + "</span>" +
        '<a class="btn btn-outline btn-sm" href="#/jobs/' + job.id + '">View job</a>' +
        "</div>" +
        "</article>"
      ).join("");
    }

    if (data.totalPages > 1) {
      paginationEl.innerHTML =
        '<div class="pagination">' +
        '<button class="btn btn-outline btn-sm" id="prev-page" type="button"' + (data.page <= 0 ? " disabled" : "") + ">Previous</button>" +
        '<span class="muted small">Page ' + (data.page + 1) + " of " + data.totalPages + "</span>" +
        '<button class="btn btn-outline btn-sm" id="next-page" type="button"' + (data.page >= data.totalPages - 1 ? " disabled" : "") + ">Next</button>" +
        "</div>";
      document.getElementById("prev-page").addEventListener("click", () => {
        jobFilters.page = Math.max(0, data.page - 1);
        loadJobsList();
        window.scrollTo({ top: 0, behavior: "smooth" });
      });
      document.getElementById("next-page").addEventListener("click", () => {
        jobFilters.page = data.page + 1;
        loadJobsList();
        window.scrollTo({ top: 0, behavior: "smooth" });
      });
    } else {
      paginationEl.innerHTML = "";
    }
  }

  /* ---------- Job detail ---------- */

  async function viewJobDetail(id) {
    app.innerHTML = '<div class="loading">Loading job...</div>';
    let job;
    try {
      job = await api("/api/jobs/" + encodeURIComponent(id));
    } catch (err) {
      app.innerHTML =
        '<div class="empty-state"><h3>Job not available</h3><p>' + esc(err.message) + "</p>" +
        '<a class="btn btn-primary" href="#/jobs">Back to jobs</a></div>';
      return;
    }

    let applyHtml;
    if (!state.user) {
      applyHtml =
        '<p class="muted small">Login with a candidate account to apply for this role.</p>' +
        '<a class="btn btn-primary" href="#/login" style="width: 100%">Login to apply</a>' +
        '<p class="hint" style="margin-top: 10px">New here? <a href="#/register">Create a candidate account</a></p>';
    } else if (state.user.role !== "CANDIDATE") {
      applyHtml = '<p class="muted small">You are logged in as a recruiter. Only candidate accounts can apply for jobs.</p>';
    } else {
      applyHtml =
        '<form id="apply-form">' +
        '<div class="field">' +
        '<label for="coverLetter">Cover letter</label>' +
        '<textarea id="coverLetter" name="coverLetter" maxlength="2000" placeholder="Tell the recruiter why you fit this role (optional)"></textarea>' +
        "</div>" +
        '<div class="field">' +
        '<label for="resume">Resume (PDF or DOCX, max 5 MB)</label>' +
        '<input id="resume" name="resume" type="file" accept=".pdf,.docx" />' +
        "</div>" +
        '<button class="btn btn-primary" type="submit" style="width: 100%">Submit application</button>' +
        "</form>";
    }

    app.innerHTML =
      '<a class="back-link" href="#/jobs">&larr; Back to all jobs</a>' +
      '<div class="detail-layout">' +
      '<article class="card detail-card">' +
      '<div style="margin-bottom: 10px"><span class="badge badge-teal">' + esc(typeLabel(job.employmentType)) + "</span></div>" +
      "<h1>" + esc(job.title) + "</h1>" +
      '<div class="company">' + esc(job.company) + "</div>" +
      '<div class="meta-row muted small" style="display:flex;gap:14px;flex-wrap:wrap">' +
      "<span>Location: " + esc(job.location) + "</span>" +
      "<span>Posted: " + esc(fmtDate(job.createdAt)) + "</span>" +
      "<span>Posted by: " + esc(job.recruiterName) + "</span>" +
      "</div>" +
      "<h2>Salary</h2>" +
      '<p class="salary">' + esc(fmtSalary(job.salaryMin, job.salaryMax)) + "</p>" +
      (job.skills ? "<h2>Skills</h2>" + skillChips(job.skills) : "") +
      "<h2>Job description</h2>" +
      '<div class="description">' + esc(job.description) + "</div>" +
      "</article>" +
      '<aside class="card apply-card">' +
      "<h2>Apply for this job</h2>" +
      applyHtml +
      "</aside>" +
      "</div>";

    const applyForm = document.getElementById("apply-form");
    if (applyForm) {
      applyForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const button = applyForm.querySelector('button[type="submit"]');
        button.disabled = true;
        button.textContent = "Submitting...";
        const formData = new FormData();
        formData.append("coverLetter", applyForm.elements.coverLetter.value);
        const file = applyForm.elements.resume.files[0];
        if (file) formData.append("resume", file);
        try {
          await api("/api/jobs/" + job.id + "/apply", { method: "POST", body: formData, isForm: true });
          toast("Application submitted successfully", "success");
          location.hash = "#/applications";
        } catch (err) {
          toast(err.message, "error");
          button.disabled = false;
          button.textContent = "Submit application";
        }
      });
    }
  }

  /* ---------- Login / Register ---------- */

  function viewLogin() {
    app.innerHTML =
      '<div class="auth-wrap"><section class="card auth-card">' +
      "<h1>Welcome back</h1>" +
      '<p class="muted">Login to apply for jobs or manage your job posts.</p>' +
      '<form id="login-form">' +
      '<div class="field"><label for="email">Email</label><input id="email" name="email" type="email" autocomplete="email" required /></div>' +
      '<div class="field"><label for="password">Password</label><input id="password" name="password" type="password" autocomplete="current-password" required /></div>' +
      '<button class="btn btn-primary" type="submit" style="width: 100%">Login</button>' +
      "</form>" +
      '<p class="hint" style="margin-top: 12px">No account? <a href="#/register">Create one</a></p>' +
      '<div class="demo-box"><strong>Demo accounts</strong>' +
      '<div>Password for both accounts: <b>Password@123</b></div>' +
      '<div class="demo-row">' +
      '<button class="btn btn-outline btn-sm" type="button" data-email="candidate@demo.com" data-password="Password@123">Candidate demo</button>' +
      '<button class="btn btn-outline btn-sm" type="button" data-email="recruiter@demo.com" data-password="Password@123">Recruiter demo</button>' +
      "</div></div>" +
      "</section></div>";

    const form = document.getElementById("login-form");
    form.querySelectorAll(".demo-row button").forEach((btn) => {
      btn.addEventListener("click", () => {
        form.elements.email.value = btn.dataset.email;
        form.elements.password.value = btn.dataset.password;
      });
    });
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const button = form.querySelector('button[type="submit"]');
      button.disabled = true;
      button.textContent = "Logging in...";
      try {
        const data = await api("/api/auth/login", {
          method: "POST",
          body: { email: form.elements.email.value.trim(), password: form.elements.password.value }
        });
        saveAuth(data);
        toast("Welcome, " + data.user.name, "success");
        location.hash = data.user.role === "RECRUITER" ? "#/recruiter" : "#/jobs";
      } catch (err) {
        toast(err.message, "error");
        button.disabled = false;
        button.textContent = "Login";
      }
    });
  }

  function viewRegister() {
    app.innerHTML =
      '<div class="auth-wrap"><section class="card auth-card">' +
      "<h1>Create your account</h1>" +
      '<p class="muted">Join as a candidate to apply for jobs, or as a recruiter to post jobs.</p>' +
      '<form id="register-form">' +
      '<div class="field"><label for="name">Full name</label><input id="name" name="name" type="text" maxlength="100" autocomplete="name" required /></div>' +
      '<div class="field"><label for="email">Email</label><input id="email" name="email" type="email" autocomplete="email" required /></div>' +
      '<div class="field"><label for="password">Password (8 to 72 characters)</label><input id="password" name="password" type="password" minlength="8" maxlength="72" autocomplete="new-password" required /></div>' +
      '<div class="field"><label for="role">I am a</label><select id="role" name="role">' +
      '<option value="CANDIDATE">Candidate looking for a job</option>' +
      '<option value="RECRUITER">Recruiter hiring for a company</option>' +
      "</select></div>" +
      '<button class="btn btn-primary" type="submit" style="width: 100%">Sign up</button>' +
      "</form>" +
      '<p class="hint" style="margin-top: 12px">Already registered? <a href="#/login">Login</a></p>' +
      "</section></div>";

    const form = document.getElementById("register-form");
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const button = form.querySelector('button[type="submit"]');
      button.disabled = true;
      button.textContent = "Creating account...";
      try {
        const data = await api("/api/auth/register", {
          method: "POST",
          body: {
            name: form.elements.name.value.trim(),
            email: form.elements.email.value.trim(),
            password: form.elements.password.value,
            role: form.elements.role.value
          }
        });
        saveAuth(data);
        toast("Account created. Welcome, " + data.user.name, "success");
        location.hash = data.user.role === "RECRUITER" ? "#/recruiter" : "#/jobs";
      } catch (err) {
        toast(err.message, "error");
        button.disabled = false;
        button.textContent = "Sign up";
      }
    });
  }

  /* ---------- Candidate applications ---------- */

  async function viewMyApplications() {
    if (!state.user) {
      location.hash = "#/login";
      return;
    }
    if (state.user.role !== "CANDIDATE") {
      notAllowed("CANDIDATE");
      return;
    }

    app.innerHTML = '<div class="section-head"><h2>My applications</h2></div><div class="loading">Loading applications...</div>';
    let applications;
    try {
      applications = await api("/api/applications/me");
    } catch (err) {
      app.innerHTML = '<div class="empty-state"><h3>Could not load applications</h3><p>' + esc(err.message) + "</p></div>";
      return;
    }

    const head = '<div class="section-head"><h2>My applications</h2>' +
      '<span class="muted small">' + applications.length + (applications.length === 1 ? " application" : " applications") + "</span></div>";

    if (!applications.length) {
      app.innerHTML = head +
        '<div class="empty-state"><h3>You have not applied to any job yet</h3>' +
        "<p>Browse open roles and submit your first application.</p>" +
        '<a class="btn btn-primary" href="#/jobs">Browse jobs</a></div>';
      return;
    }

    app.innerHTML = head +
      '<div class="grid">' +
      applications.map((item) =>
        '<article class="card job-card">' +
        '<div class="applicant-head">' +
        "<div>" +
        "<h3>" + esc(item.jobTitle) + "</h3>" +
        '<div class="muted small">' + esc(item.company) + "</div>" +
        "</div>" +
        '<span class="' + (STATUS_CLASSES[item.status] || "badge") + '">' + esc(item.status) + "</span>" +
        "</div>" +
        '<div class="meta-row muted small">Applied on ' + esc(fmtDate(item.appliedAt)) + "</div>" +
        (item.resumeFileName ? '<div class="small muted">Resume: ' + esc(item.resumeFileName) + "</div>" : "") +
        (item.coverLetter ? '<div class="cover-letter">' + esc(item.coverLetter) + "</div>" : "") +
        '<div class="card-foot"><span></span><a class="btn btn-outline btn-sm" href="#/jobs/' + item.jobId + '">View job</a></div>' +
        "</article>"
      ).join("") +
      "</div>";
  }

  /* ---------- Recruiter dashboard ---------- */

  async function viewRecruiterDashboard() {
    if (!state.user) {
      location.hash = "#/login";
      return;
    }
    if (state.user.role !== "RECRUITER") {
      notAllowed("RECRUITER");
      return;
    }

    app.innerHTML =
      '<div class="section-head">' +
      '<div><h2>Recruiter dashboard</h2><div class="muted small">Post jobs, review applicants and update their status.</div></div>' +
      '<a class="btn btn-primary" href="#/recruiter/new">Post a job</a>' +
      "</div>" +
      '<div id="recruiter-jobs"><div class="loading">Loading your jobs...</div></div>';

    const container = document.getElementById("recruiter-jobs");
    let jobs;
    try {
      jobs = await api("/api/recruiter/jobs");
    } catch (err) {
      container.innerHTML = '<div class="empty-state"><h3>Could not load your jobs</h3><p>' + esc(err.message) + "</p></div>";
      return;
    }

    if (!jobs.length) {
      container.innerHTML =
        '<div class="empty-state"><h3>You have not posted any job yet</h3>' +
        "<p>Create your first job post to start getting applications.</p>" +
        '<a class="btn btn-primary" href="#/recruiter/new">Post a job</a></div>';
      return;
    }

    container.innerHTML = '<div class="grid">' +
      jobs.map((job) =>
        '<article class="card job-manage">' +
        '<div class="job-manage-head">' +
        "<div>" +
        "<h3 style=\"margin:0 0 2px;font-size:1.02rem\">" + esc(job.title) + "</h3>" +
        '<div class="muted small">' + esc(job.company) + " &middot; " + esc(job.location) + "</div>" +
        "</div>" +
        '<span class="' + (job.active ? "badge badge-green" : "badge badge-gray") + '">' + (job.active ? "Active" : "Closed") + "</span>" +
        "</div>" +
        '<div class="meta-row muted small" style="display:flex;gap:10px;flex-wrap:wrap">' +
        "<span>" + esc(typeLabel(job.employmentType)) + "</span>" +
        "<span>" + esc(fmtSalary(job.salaryMin, job.salaryMax)) + "</span>" +
        "<span>Posted " + esc(fmtDate(job.createdAt)) + "</span>" +
        "</div>" +
        '<div class="job-manage-actions">' +
        '<a class="btn btn-primary btn-sm" href="#/recruiter/job/' + job.id + '/applicants">Applicants</a>' +
        (job.active ? '<a class="btn btn-outline btn-sm" href="#/recruiter/edit/' + job.id + '">Edit</a>' : "") +
        (job.active ? '<button class="btn btn-danger btn-sm close-job" type="button" data-id="' + job.id + '">Close job</button>' : "") +
        "</div>" +
        "</article>"
      ).join("") +
      "</div>";

    container.querySelectorAll(".close-job").forEach((button) => {
      button.addEventListener("click", async () => {
        if (!window.confirm("Close this job? Candidates will no longer see it or apply.")) return;
        button.disabled = true;
        try {
          await api("/api/jobs/" + button.dataset.id, { method: "DELETE" });
          toast("Job closed", "success");
          viewRecruiterDashboard();
        } catch (err) {
          toast(err.message, "error");
          button.disabled = false;
        }
      });
    });
  }

  /* ---------- Recruiter: job form ---------- */

  async function viewJobForm(jobId) {
    if (!state.user) {
      location.hash = "#/login";
      return;
    }
    if (state.user.role !== "RECRUITER") {
      notAllowed("RECRUITER");
      return;
    }

    let job = null;
    if (jobId) {
      app.innerHTML = '<div class="loading">Loading job...</div>';
      try {
        job = await api("/api/jobs/" + encodeURIComponent(jobId));
      } catch (err) {
        app.innerHTML =
          '<div class="empty-state"><h3>Could not load this job</h3><p>' + esc(err.message) + "</p>" +
          '<a class="btn btn-primary" href="#/recruiter">Back to dashboard</a></div>';
        return;
      }
    }

    const typeOptions = Object.keys(TYPE_LABELS).map((key) =>
      '<option value="' + key + '">' + TYPE_LABELS[key] + "</option>"
    ).join("");

    app.innerHTML =
      '<div class="section-head"><h2>' + (job ? "Edit job" : "Post a new job") + "</h2>" +
      '<a class="btn btn-ghost btn-sm" href="#/recruiter">Back to dashboard</a></div>' +
      '<section class="card form-card">' +
      '<form id="job-form">' +
      '<div class="field"><label for="title">Job title</label><input id="title" name="title" maxlength="150" required /></div>' +
      '<div class="field-row">' +
      '<div class="field"><label for="company">Company</label><input id="company" name="company" maxlength="120" required /></div>' +
      '<div class="field"><label for="location">Location</label><input id="location" name="location" maxlength="120" placeholder="Pune, Maharashtra or Remote" required /></div>' +
      "</div>" +
      '<div class="field-row">' +
      '<div class="field"><label for="employmentType">Employment type</label><select id="employmentType" name="employmentType">' + typeOptions + "</select></div>" +
      '<div class="field"><label for="skills">Skills (comma separated)</label><input id="skills" name="skills" maxlength="500" placeholder="Java, Spring Boot, MySQL" /></div>' +
      "</div>" +
      '<div class="field-row">' +
      '<div class="field"><label for="salaryMin">Minimum salary (INR)</label><input id="salaryMin" name="salaryMin" type="number" min="0" /></div>' +
      '<div class="field"><label for="salaryMax">Maximum salary (INR)</label><input id="salaryMax" name="salaryMax" type="number" min="0" /></div>' +
      "</div>" +
      '<div class="field"><label for="description">Job description</label><textarea id="description" name="description" maxlength="5000" required placeholder="Responsibilities, requirements and what the team does"></textarea></div>' +
      '<div class="form-actions">' +
      '<button class="btn btn-primary" type="submit">' + (job ? "Save changes" : "Publish job") + "</button>" +
      '<a class="btn btn-ghost" href="#/recruiter">Cancel</a>' +
      "</div>" +
      "</form>" +
      "</section>";

    const form = document.getElementById("job-form");
    if (job) {
      form.elements.title.value = job.title;
      form.elements.company.value = job.company;
      form.elements.location.value = job.location;
      form.elements.employmentType.value = job.employmentType;
      form.elements.skills.value = job.skills || "";
      form.elements.salaryMin.value = job.salaryMin != null ? job.salaryMin : "";
      form.elements.salaryMax.value = job.salaryMax != null ? job.salaryMax : "";
      form.elements.description.value = job.description;
    }

    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const button = form.querySelector('button[type="submit"]');
      button.disabled = true;
      button.textContent = "Saving...";
      const payload = {
        title: form.elements.title.value.trim(),
        company: form.elements.company.value.trim(),
        location: form.elements.location.value.trim(),
        description: form.elements.description.value.trim(),
        skills: form.elements.skills.value.trim() || null,
        employmentType: form.elements.employmentType.value,
        salaryMin: form.elements.salaryMin.value === "" ? null : Number(form.elements.salaryMin.value),
        salaryMax: form.elements.salaryMax.value === "" ? null : Number(form.elements.salaryMax.value)
      };
      try {
        await api(job ? "/api/jobs/" + job.id : "/api/jobs", {
          method: job ? "PUT" : "POST",
          body: payload
        });
        toast(job ? "Job updated" : "Job published", "success");
        location.hash = "#/recruiter";
      } catch (err) {
        toast(err.message, "error");
        button.disabled = false;
        button.textContent = job ? "Save changes" : "Publish job";
      }
    });
  }

  /* ---------- Recruiter: applicants ---------- */

  async function downloadResume(applicationId, filename) {
    try {
      const res = await fetch("/api/applications/" + applicationId + "/resume", {
        headers: { Authorization: "Bearer " + state.token }
      });
      if (!res.ok) {
        let message = "Could not download resume";
        try {
          const data = await res.json();
          if (data && data.message) message = data.message;
        } catch (e) {
          // ignore
        }
        throw new Error(message);
      }
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = filename || "resume";
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      toast(err.message, "error");
    }
  }

  async function viewApplicants(jobId) {
    if (!state.user) {
      location.hash = "#/login";
      return;
    }
    if (state.user.role !== "RECRUITER") {
      notAllowed("RECRUITER");
      return;
    }

    app.innerHTML = '<div class="loading">Loading applicants...</div>';
    let applications;
    let job = null;
    try {
      const results = await Promise.all([
        api("/api/jobs/" + encodeURIComponent(jobId) + "/applications"),
        api("/api/recruiter/jobs")
      ]);
      applications = results[0];
      job = (results[1] || []).find((item) => String(item.id) === String(jobId)) || null;
    } catch (err) {
      app.innerHTML =
        '<div class="empty-state"><h3>Could not load applicants</h3><p>' + esc(err.message) + "</p>" +
        '<a class="btn btn-primary" href="#/recruiter">Back to dashboard</a></div>';
      return;
    }

    const title = job ? job.title : "Job #" + esc(jobId);
    const subtitle = job ? [job.company, job.location].filter(Boolean).join(" \u00B7 ") : "";

    let body;
    if (!applications.length) {
      body = '<div class="empty-state"><h3>No applications yet</h3><p>Share this job post to get applications.</p></div>';
    } else {
      body = '<div class="grid">' +
        applications.map((item) => {
          const options = ["APPLIED", "SHORTLISTED", "REJECTED", "HIRED"].map((status) =>
            '<option value="' + status + '"' + (item.status === status ? " selected" : "") + ">" + status + "</option>"
          ).join("");
          return '<article class="card applicant-card">' +
            '<div class="applicant-head">' +
            "<div>" +
            "<h3>" + esc(item.candidateName) + "</h3>" +
            '<div class="muted small">' + esc(item.candidateEmail) + "</div>" +
            "</div>" +
            '<span class="' + (STATUS_CLASSES[item.status] || "badge") + '">' + esc(item.status) + "</span>" +
            "</div>" +
            '<div class="muted small">Applied on ' + esc(fmtDate(item.appliedAt)) + "</div>" +
            (item.coverLetter ? '<div class="cover-letter">' + esc(item.coverLetter) + "</div>" : "") +
            '<div class="form-actions" style="margin-top:4px">' +
            (item.hasResume
              ? '<button class="btn btn-outline btn-sm resume-btn" type="button" data-id="' + item.id + '" data-name="' + esc(item.resumeFileName || "resume") + '">Download resume</button>'
              : '<span class="muted small">No resume attached</span>') +
            "</div>" +
            '<div class="field" style="margin:6px 0 0">' +
            '<label for="status-' + item.id + '">Application status</label>' +
            '<select class="status-select status-change" id="status-' + item.id + '" data-id="' + item.id + '">' + options + "</select>" +
            "</div>" +
            "</article>";
        }).join("") +
        "</div>";
    }

    app.innerHTML =
      '<a class="back-link" href="#/recruiter">&larr; Back to dashboard</a>' +
      '<div class="section-head">' +
      '<div><h2>Applicants for ' + esc(title) + "</h2>" +
      (subtitle ? '<div class="muted small">' + esc(subtitle) + "</div>" : "") +
      "</div>" +
      '<span class="muted small">' + applications.length + (applications.length === 1 ? " applicant" : " applicants") + "</span>" +
      "</div>" + body;

    app.querySelectorAll(".resume-btn").forEach((button) => {
      button.addEventListener("click", () => downloadResume(button.dataset.id, button.dataset.name));
    });

    app.querySelectorAll(".status-change").forEach((select) => {
      select.addEventListener("change", async () => {
        select.disabled = true;
        try {
          const updated = await api("/api/applications/" + select.dataset.id + "/status", {
            method: "PATCH",
            body: { status: select.value }
          });
          toast("Status updated to " + updated.status, "success");
          viewApplicants(jobId);
        } catch (err) {
          toast(err.message, "error");
          select.disabled = false;
        }
      });
    });
  }

  /* ---------- Router ---------- */

  async function router() {
    const raw = location.hash.replace(/^#\/?/, "");
    const parts = raw.split("/").filter(Boolean);
    const section = parts[0] || "jobs";
    renderNav(parts);
    try {
      if (section === "jobs" && parts[1]) {
        await viewJobDetail(parts[1]);
      } else if (section === "jobs") {
        await viewJobs();
      } else if (section === "login") {
        viewLogin();
      } else if (section === "register") {
        viewRegister();
      } else if (section === "applications") {
        await viewMyApplications();
      } else if (section === "recruiter" && parts[1] === "new") {
        await viewJobForm(null);
      } else if (section === "recruiter" && parts[1] === "edit" && parts[2]) {
        await viewJobForm(parts[2]);
      } else if (section === "recruiter" && parts[1] === "job" && parts[2] && parts[3] === "applicants") {
        await viewApplicants(parts[2]);
      } else if (section === "recruiter") {
        await viewRecruiterDashboard();
      } else {
        location.hash = "#/jobs";
      }
    } catch (err) {
      app.innerHTML =
        '<div class="empty-state"><h3>Something went wrong</h3><p>' + esc(err.message) + "</p>" +
        '<a class="btn btn-primary" href="#/jobs">Back to jobs</a></div>';
    }
  }

  window.addEventListener("hashchange", router);
  router();
})();
