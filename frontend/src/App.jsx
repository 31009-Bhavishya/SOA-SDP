import React, { useEffect, useMemo, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8086';
const EMPTY_JOB = {
  title: '', companyName: '', location: '', category: 'Software Development',
  experienceLevel: 'Entry-level', employmentType: 'Full-time', workMode: 'Hybrid',
  salaryMin: '', salaryMax: '', openings: 1, applicationDeadline: '',
  description: '', responsibilities: '', requiredSkills: '', qualifications: '',
  recruiterName: ''
};
const APPLICATION_STATUSES = [
  'Applied', 'Under Review', 'Shortlisted', 'Interview Scheduled', 'Selected', 'Rejected'
];
const CATEGORIES = [
  'Software Development', 'Data & Analytics', 'AI & Machine Learning',
  'Cloud & Infrastructure', 'Security', 'Design', 'Business & Operations',
  'Quality Engineering', 'Product'
];

function getStoredUser() {
  try {
    const stored = JSON.parse(sessionStorage.getItem('talentsync.user') || 'null');
    if (!stored || typeof stored.token !== 'string' || !stored.token.trim()) {
      sessionStorage.removeItem('talentsync.user');
      return null;
    }
    return stored;
  } catch {
    sessionStorage.removeItem('talentsync.user');
    return null;
  }
}

async function api(path, options = {}, token) {
  const headers = new Headers(options.headers || {});
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) headers.set('Authorization', `Bearer ${token}`);
  const response = await fetch(`${API_BASE}${path}`, { ...options, headers });
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }
  if (!response.ok) {
    const fallbackMessages = {
      401: 'Your session is invalid or expired. Please sign in again.',
      403: 'You do not have permission to perform this action.',
      404: 'The requested record could not be found.',
      503: 'The service is temporarily unavailable. Please try again shortly.'
    };
    const message = typeof data === 'string'
      ? data
      : data?.detail || data?.message || fallbackMessages[response.status] || `Request failed (${response.status})`;
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }
  return data;
}

function money(value) {
  if (value === null || value === undefined || value === '') return 'Salary not listed';
  return `₹${Number(value).toLocaleString('en-IN')} / year`;
}

function formatDate(value) {
  if (!value) return 'Not specified';
  return new Date(value).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
}

function App() {
  const [user, setUser] = useState(getStoredUser);
  const [page, setPage] = useState('jobs');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [jobs, setJobs] = useState([]);
  const [jobsLoading, setJobsLoading] = useState(true);
  const [filters, setFilters] = useState({ q: '', location: '', category: '', experienceLevel: '', employmentType: '', workMode: '', sort: 'newest' });
  const [appliedFilters, setAppliedFilters] = useState(filters);
  const [selectedJob, setSelectedJob] = useState(null);
  const [applications, setApplications] = useState([]);
  const [profile, setProfile] = useState(null);
  const [recruiterJobs, setRecruiterJobs] = useState([]);
  const [applicantCount, setApplicantCount] = useState(0);
  const [managedJob, setManagedJob] = useState(null);
  const [applicants, setApplicants] = useState([]);
  const [recruiterApplications, setRecruiterApplications] = useState([]);
  const [recruiterApplicationsLoading, setRecruiterApplicationsLoading] = useState(false);
  const [interviews, setInterviews] = useState([]);
  const [editingInterviewId, setEditingInterviewId] = useState(null);
  const [authMode, setAuthMode] = useState('login');
  const [authForm, setAuthForm] = useState({ fullName: '', email: '', password: '', role: 'CANDIDATE' });
  const [jobForm, setJobForm] = useState(EMPTY_JOB);
  const [editingJobId, setEditingJobId] = useState(null);
  const [applicationForm, setApplicationForm] = useState({ coverNote: '', resumeUrl: '' });
  const [profileForm, setProfileForm] = useState({ fullName: '', phone: '', skills: '', headline: '', location: '', experienceSummary: '', resumeUrl: '' });
  const [interviewForm, setInterviewForm] = useState({ applicationId: '', interviewAt: '', mode: 'Remote', location: '', meetingLink: '', title: '', department: '', notes: '', interviewType: 'Technical' });

  const isRecruiter = user?.role === 'RECRUITER';
  const isCandidate = user?.role === 'CANDIDATE';
  const applicationCounts = useMemo(() => applications.reduce((counts, item) => {
    counts[item.status] = (counts[item.status] || 0) + 1;
    return counts;
  }, {}), [applications]);

  function notify(text) {
    setMessage(text);
    setError('');
    window.setTimeout(() => setMessage(''), 3500);
  }

  function reportFailure(reason) {
    setError(reason?.message || 'Something went wrong. Please try again.');
    setMessage('');
  }

  function navigate(nextPage) {
    setError('');
    setMessage('');
    setPage(nextPage);
  }

  function signOut() {
    sessionStorage.removeItem('talentsync.user');
    setUser(null);
    setApplications([]);
    setRecruiterJobs([]);
    setRecruiterApplications([]);
    setProfile(null);
    setSelectedJob(null);
    navigate('jobs');
    notify('You have signed out.');
  }

  async function loadJobs(search = appliedFilters) {
    setJobsLoading(true);
    const params = new URLSearchParams();
    Object.entries(search).forEach(([key, value]) => {
      if (value) params.set(key, value);
    });
    try {
      const result = await api(`/api/jobs${params.size ? `?${params}` : ''}`, {}, user?.token);
      setJobs(Array.isArray(result) ? result : result?.content || []);
      setError('');
    } catch (reason) {
      setJobs([]);
      reportFailure(reason);
    } finally {
      setJobsLoading(false);
    }
  }

  async function loadRecruiterOverview() {
    setRecruiterApplicationsLoading(true);
    try {
      const [ownedJobs, scheduled] = await Promise.all([
        api('/api/jobs/mine', {}, user?.token),
        api('/api/recruitment', {}, user?.token)
      ]);
      const owned = Array.isArray(ownedJobs) ? ownedJobs : [];
      setRecruiterJobs(owned);
      setInterviews(Array.isArray(scheduled) ? scheduled : []);
      const applicationsByJob = await Promise.all(
        owned.map((job) => api(`/api/applications/job/${job.id}`, {}, user?.token))
      );
      const ownedApplications = applicationsByJob.flat();
      setRecruiterApplications(ownedApplications);
      setApplicantCount(ownedApplications.length);
    } catch (reason) {
      setRecruiterApplications([]);
      reportFailure(reason);
    } finally {
      setRecruiterApplicationsLoading(false);
    }
  }

  useEffect(() => {
    loadJobs();
  }, [appliedFilters]);

  async function loadRecruiterJobs() {
    try {
      const result = await api('/api/jobs/mine', {}, user?.token);
      setRecruiterJobs(Array.isArray(result) ? result : []);
    } catch (reason) {
      reportFailure(reason);
    }
  }

  useEffect(() => {
    if (page === 'applications' && isCandidate) {
      api('/api/applications/mine', {}, user.token)
        .then(setApplications)
        .catch(reportFailure);
    }
    if (page === 'candidate-dashboard' && isCandidate) {
      Promise.all([
        api('/api/applications/mine', {}, user.token),
        api('/api/recruitment/mine', {}, user.token)
      ])
        .then(([ownApplications, ownInterviews]) => {
          setApplications(ownApplications);
          setInterviews(ownInterviews);
        })
        .catch(reportFailure);
    }
    if (page === 'candidate-interviews' && isCandidate) {
      api('/api/recruitment/mine', {}, user.token)
        .then(setInterviews)
        .catch(reportFailure);
    }
    if (page === 'profile' && user) {
      api('/api/profiles/me', {}, user.token)
        .then((result) => {
          setProfile(result);
          setProfileForm({
            fullName: result.fullName || user.fullName || '',
            phone: result.phone || '',
            skills: result.skills || '',
            headline: result.headline || '',
            location: result.location || '',
            experienceSummary: result.experienceSummary || '',
            resumeUrl: result.resumeUrl || ''
          });
        })
        .catch((reason) => {
          if (reason.status === 404) {
            setProfile(null);
            setProfileForm((current) => ({ ...current, fullName: user.fullName || '' }));
          } else reportFailure(reason);
        });
    }
    if (page === 'recruiter' && isRecruiter) loadRecruiterJobs();
    if (page === 'dashboard' && isRecruiter) loadRecruiterOverview();
    if (page === 'interviews' && isRecruiter) loadRecruiterOverview();
  }, [page, user]);

  useEffect(() => {
    if (page !== 'applicants' || !managedJob || !user?.token) return;
    api(`/api/applications/job/${managedJob.id}`, {}, user.token)
      .then(setApplicants)
      .catch(reportFailure);
  }, [page, managedJob, user]);

  async function submitAuth(event) {
    event.preventDefault();
    setBusy(true);
    try {
      const path = authMode === 'login' ? '/api/auth/login' : '/api/auth/register';
      const result = await api(path, { method: 'POST', body: JSON.stringify(authForm) });
      if (authMode === 'register') {
        setAuthMode('login');
        setAuthForm((current) => ({ ...current, password: '' }));
        notify('Account created. Sign in to continue.');
        return;
      }
      if (typeof result?.token !== 'string' || !result.token.trim()) {
        throw new Error(
          'Authentication service did not return a session token. Restart AuthService1, then sign in again.'
        );
      }
      sessionStorage.setItem('talentsync.user', JSON.stringify(result));
      setUser(result);
      setAuthForm({ fullName: '', email: '', password: '', role: 'CANDIDATE' });
      navigate(result.role === 'RECRUITER' ? 'dashboard' : 'candidate-dashboard');
      notify(`Welcome, ${result.fullName}.`);
    } catch (reason) {
      reportFailure(reason);
    } finally {
      setBusy(false);
    }
  }

  async function openJob(job) {
    setSelectedJob(null);
    navigate('details');
    try {
      setSelectedJob(await api(`/api/jobs/${job.id}`, {}, user?.token));
    } catch (reason) {
      reportFailure(reason);
    }
  }

  async function submitApplication(event) {
    event.preventDefault();
    if (!isCandidate) {
      setAuthMode('login');
      navigate('auth');
      notify('Sign in as a job seeker to apply.');
      return;
    }
    setBusy(true);
    try {
      await api('/api/applications', {
        method: 'POST',
        body: JSON.stringify({ jobId: selectedJob.id, ...applicationForm })
      }, user.token);
      setApplicationForm({ coverNote: '', resumeUrl: '' });
      notify('Your application has been submitted.');
      navigate('applications');
    } catch (reason) {
      reportFailure(reason);
    } finally {
      setBusy(false);
    }
  }

  function startCreateJob() {
    setEditingJobId(null);
    setJobForm(EMPTY_JOB);
    navigate('job-form');
  }

  function startEditJob(job) {
    setEditingJobId(job.id);
    setJobForm({
      ...EMPTY_JOB,
      ...job,
      salaryMin: job.salaryMin ?? '',
      salaryMax: job.salaryMax ?? '',
      applicationDeadline: job.applicationDeadline || ''
    });
    navigate('job-form');
  }

  async function submitJob(event) {
    event.preventDefault();
    setBusy(true);
    const body = {
      ...jobForm,
      salaryMin: jobForm.salaryMin === '' ? null : Number(jobForm.salaryMin),
      salaryMax: jobForm.salaryMax === '' ? null : Number(jobForm.salaryMax),
      openings: Number(jobForm.openings),
      applicationDeadline: jobForm.applicationDeadline || null
    };
    try {
      await api(editingJobId ? `/api/jobs/${editingJobId}` : '/api/jobs', {
        method: editingJobId ? 'PUT' : 'POST',
        body: JSON.stringify(body)
      }, user.token);
      await loadRecruiterJobs();
      await loadJobs();
      notify(editingJobId ? 'Job listing updated.' : 'Job listing published.');
      navigate('recruiter');
    } catch (reason) {
      reportFailure(reason);
    } finally {
      setBusy(false);
    }
  }

  async function deleteJob(job) {
    if (!window.confirm(`Delete "${job.title}" at ${job.companyName}?`)) return;
    try {
      await api(`/api/jobs/${job.id}`, { method: 'DELETE' }, user.token);
      setRecruiterJobs((items) => items.filter((item) => item.id !== job.id));
      await loadJobs();
      notify('Job listing deleted.');
    } catch (reason) {
      reportFailure(reason);
    }
  }

  async function updateApplicationStatus(application, status) {
    try {
      await api(`/api/applications/${application.id}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status })
      }, user.token);
      setApplicants((items) => items.map((item) => item.id === application.id ? { ...item, status } : item));
      notify(`Application marked ${status.toLowerCase()}.`);
    } catch (reason) {
      reportFailure(reason);
    }
  }

  async function withdrawApplication(application) {
    if (!window.confirm('Withdraw this application?')) return;
    try {
      await api(`/api/applications/${application.id}`, { method: 'DELETE' }, user.token);
      setApplications((items) => items.map((item) => item.id === application.id ? { ...item, status: 'Withdrawn' } : item));
      notify('Application withdrawn.');
    } catch (reason) {
      reportFailure(reason);
    }
  }

  async function openApplicantProfile(email) {
    try {
      const result = await api(`/api/profiles/${encodeURIComponent(email)}`, {}, user.token);
      setProfile(result);
      navigate('applicant-profile');
    } catch (reason) {
      reportFailure(reason);
    }
  }

  async function submitProfile(event) {
    event.preventDefault();
    setBusy(true);
    try {
      const result = await api('/api/profiles/me', {
        method: 'PUT',
        body: JSON.stringify(profileForm)
      }, user.token);
      setProfile(result);
      notify('Profile saved.');
    } catch (reason) {
      reportFailure(reason);
    } finally {
      setBusy(false);
    }
  }

  async function scheduleInterview(event) {
    event.preventDefault();
    setBusy(true);
    try {
      const updating = editingInterviewId !== null;
      const applicationId = Number(interviewForm.applicationId);
      if (!updating && !recruiterApplications.some((application) => Number(application.id) === applicationId)) {
        throw new Error('Select an application from your applicant list before scheduling.');
      }
      const requestBody = updating
        ? {
          interviewAt: interviewForm.interviewAt,
          mode: interviewForm.mode,
          location: interviewForm.location,
          meetingLink: interviewForm.meetingLink,
          interviewType: interviewForm.interviewType
        }
        : {
          applicationId,
          title: interviewForm.title,
          department: interviewForm.department,
          notes: interviewForm.notes,
          interviewAt: interviewForm.interviewAt,
          mode: interviewForm.mode,
          location: interviewForm.location,
          meetingLink: interviewForm.meetingLink,
          interviewType: interviewForm.interviewType
        };
      const result = await api(updating ? `/api/recruitment/${editingInterviewId}/interview` : '/api/recruitment', {
        method: updating ? 'PUT' : 'POST',
        body: JSON.stringify(requestBody)
      }, user.token);
      setEditingInterviewId(null);
      setInterviewForm({ applicationId: '', interviewAt: '', mode: 'Remote', location: '', meetingLink: '', title: '', department: '', notes: '', interviewType: 'Technical' });
      if (result.notificationStatus === 'SENT') {
        notify(updating
          ? 'Interview rescheduled successfully. Updated candidate notification email sent.'
          : 'Interview scheduled successfully. Candidate notification email sent.');
      } else if (result.notificationStatus === 'FAILED') {
        notify(updating
          ? 'Interview rescheduled successfully, but the updated notification email could not be sent.'
          : 'Interview scheduled successfully, but the notification email could not be sent.');
      } else if (result.notificationStatus === 'NOT_SENT_DUPLICATE') {
        notify(updating
          ? 'No interview details changed; no duplicate notification email was sent.'
          : 'An interview is already scheduled for this application; no duplicate email was sent.');
      } else {
        notify(`${updating ? 'Interview rescheduled' : 'Interview scheduled'} successfully, but notification status could not be confirmed.`);
      }
      try {
        const updated = await api('/api/recruitment', {}, user.token);
        setInterviews(updated);
      } catch (reason) {
        reportFailure(reason);
      }
    } catch (reason) {
      reportFailure(reason);
    } finally {
      setBusy(false);
    }
  }

  async function updateInterviewStatus(interview, status) {
    try {
      const result = await api(`/api/recruitment/${interview.id}/interview-status`, {
        method: 'PATCH',
        body: JSON.stringify({ status })
      }, user.token);
      setInterviews((items) => items.map((item) => item.id === interview.id
        ? { ...item, interviewStatus: status, notificationStatus: result.notificationStatus }
        : item));
      if (status === 'Cancelled' && result.notificationStatus === 'SENT') {
        notify('Interview cancelled successfully. Candidate cancellation email sent.');
      } else if (status === 'Cancelled' && result.notificationStatus === 'FAILED') {
        notify('Interview cancelled successfully, but the cancellation email could not be sent.');
      } else if (status === 'Cancelled' && result.notificationStatus === 'NOT_SENT_DUPLICATE') {
        notify('Interview is already cancelled; no duplicate cancellation email was sent.');
      } else if (status === 'Cancelled') {
        notify('Interview cancelled successfully, but notification status could not be confirmed.');
      } else {
        notify('Interview status updated.');
      }
    } catch (reason) {
      reportFailure(reason);
    }
  }

  function changeField(setter) {
    return (event) => setter((current) => ({ ...current, [event.target.name]: event.target.value }));
  }

  const navigation = (
    <header className="topbar">
      <button className="brand" onClick={() => navigate('jobs')} aria-label="TalentSync home">
        <span className="brand-mark">T</span><span>Talent<span className="brand-accent">Sync</span></span>
      </button>
      <nav className="nav-links" aria-label="Main navigation">
        <button className={page === 'jobs' ? 'nav-active' : ''} onClick={() => navigate('jobs')}>Browse jobs</button>
        {isCandidate && <>
          <button className={page === 'candidate-dashboard' ? 'nav-active' : ''} onClick={() => navigate('candidate-dashboard')}>Dashboard</button>
          <button className={page === 'applications' ? 'nav-active' : ''} onClick={() => navigate('applications')}>My applications</button>
          <button className={page === 'candidate-interviews' ? 'nav-active' : ''} onClick={() => navigate('candidate-interviews')}>Interviews</button>
          <button className={page === 'profile' ? 'nav-active' : ''} onClick={() => navigate('profile')}>Profile</button>
        </>}
        {isRecruiter && <>
          <button className={page === 'dashboard' ? 'nav-active' : ''} onClick={() => navigate('dashboard')}>Dashboard</button>
          <button className={page === 'recruiter' ? 'nav-active' : ''} onClick={() => navigate('recruiter')}>My jobs</button>
          <button className={page === 'interviews' ? 'nav-active' : ''} onClick={() => navigate('interviews')}>Interviews</button>
        </>}
      </nav>
      <div className="nav-account">
        {user
          ? <><span className="user-chip">{user.fullName}</span><button className="button button-outline button-small" onClick={signOut}>Sign out</button></>
          : <><button className="button button-quiet button-small" onClick={() => { setAuthMode('login'); navigate('auth'); }}>Sign in</button><button className="button button-primary button-small" onClick={() => { setAuthMode('register'); navigate('auth'); }}>Get started</button></>}
      </div>
    </header>
  );

  return (
    <div className="app-shell">
      {navigation}
      {message && <div className="toast toast-success" role="status">{message}</div>}
      {error && <div className="toast toast-error" role="alert">{error}<button onClick={() => setError('')} aria-label="Dismiss error">×</button></div>}

      {page === 'jobs' && <>
        <section className="hero">
          <div className="hero-copy">
            <span className="eyebrow"><span className="eyebrow-dot" /> A better way to find your next role</span>
            <h1>Find work that<br /><span>moves you forward.</span></h1>
            <p>Discover thoughtful teams and opportunities built for your next chapter.</p>
            <button className="button button-primary button-large" onClick={() => document.getElementById('job-search')?.scrollIntoView({ behavior: 'smooth' })}>Explore open roles <span aria-hidden="true">→</span></button>
            <div className="hero-proof"><span className="proof-avatars">TS</span><span>New opportunities, refreshed daily</span></div>
          </div>
          <div className="hero-art" aria-hidden="true">
            <div className="hero-card hero-card-main"><div className="hero-card-icon">✳</div><div><b>Make your next move</b><span>Meaningful work starts here.</span></div><i>↗</i></div>
            <div className="hero-orbit orbit-one" /><div className="hero-orbit orbit-two" />
            <div className="hero-sticker">Your next<br />chapter<span>✦</span></div>
            <div className="hero-card hero-card-note"><span className="note-check">✓</span><div><b>Good fit found</b><span>Ready when you are</span></div></div>
          </div>
        </section>
        <main className="content-wrap" id="job-search">
          <div className="section-heading">
            <div><span className="eyebrow">OPPORTUNITIES</span><h2>Find your next role</h2><p>Explore open roles from teams ready to meet you.</p></div>
            <span className="result-count">{jobs.length} roles to explore</span>
          </div>
          <form className="search-panel" onSubmit={(event) => { event.preventDefault(); setAppliedFilters({ ...filters }); }}>
            <label className="search-query"><span>⌕</span><input name="q" value={filters.q} onChange={changeField(setFilters)} placeholder="Job title or company" aria-label="Search title or company" /></label>
            <label><span className="field-label">Location</span><input name="location" value={filters.location} onChange={changeField(setFilters)} placeholder="City or remote" /></label>
            <label><span className="field-label">Category</span><select name="category" value={filters.category} onChange={changeField(setFilters)}><option value="">All categories</option>{CATEGORIES.map((item) => <option key={item}>{item}</option>)}</select></label>
            <button className="button button-primary" type="submit">Search roles</button>
          </form>
          <div className="browse-layout">
            <aside className="filter-panel">
              <div className="filter-title"><h3>Refine your search</h3><button type="button" onClick={() => { const clean = { q: '', location: '', category: '', experienceLevel: '', employmentType: '', workMode: '', sort: 'newest' }; setFilters(clean); setAppliedFilters(clean); }}>Reset</button></div>
              <FilterSelect label="Experience" name="experienceLevel" value={filters.experienceLevel} onChange={changeField(setFilters)} options={['Internship', 'Entry-level', 'Mid-level', 'Senior']} />
              <FilterSelect label="Employment type" name="employmentType" value={filters.employmentType} onChange={changeField(setFilters)} options={['Full-time', 'Part-time', 'Contract', 'Internship']} />
              <FilterSelect label="Work mode" name="workMode" value={filters.workMode} onChange={changeField(setFilters)} options={['Remote', 'Hybrid', 'On-site']} />
              <label className="filter-label">Sort by<select value={filters.sort} name="sort" onChange={changeField(setFilters)}><option value="newest">Most recent</option><option value="salarydesc">Highest salary</option><option value="salaryasc">Lowest salary</option></select></label>
              <button className="button button-outline apply-filters" type="button" onClick={() => setAppliedFilters({ ...filters })}>Apply filters</button>
            </aside>
            <section className="job-results" aria-live="polite">
              {jobsLoading ? <Loading text="Finding opportunities…" /> : jobs.length
                ? jobs.map((job) => <JobCard key={job.id} job={job} onOpen={openJob} />)
                : <EmptyState title="No roles match those filters" detail="Try broadening your search or clearing one of the filters." action="Clear filters" onAction={() => { const clean = { q: '', location: '', category: '', experienceLevel: '', employmentType: '', workMode: '', sort: 'newest' }; setFilters(clean); setAppliedFilters(clean); }} />}
            </section>
          </div>
        </main>
      </>}

      {page === 'auth' && <main className="auth-page content-wrap">
        <section className="auth-intro"><span className="eyebrow">YOUR NEXT CHAPTER</span><h1>{authMode === 'login' ? 'Welcome back.' : 'Make room for what’s next.'}</h1><p>{authMode === 'login' ? 'Sign in to pick up where you left off.' : 'Create your account and connect with opportunities that fit.'}</p><div className="auth-note"><span>✦</span><p>One place for good people and meaningful work.</p></div></section>
        <form className="form-card auth-card" onSubmit={submitAuth}>
          <h2>{authMode === 'login' ? 'Sign in' : 'Create an account'}</h2>
          <p className="muted">{authMode === 'login' ? 'Enter your details below.' : 'It takes less than a minute.'}</p>
          {authMode === 'register' && <Field label="Full name" name="fullName" value={authForm.fullName} onChange={changeField(setAuthForm)} required autoComplete="name" />}
          <Field label="Email address" name="email" type="email" value={authForm.email} onChange={changeField(setAuthForm)} required autoComplete="email" />
          <Field label="Password" name="password" type="password" value={authForm.password} onChange={changeField(setAuthForm)} required minLength={8} maxLength={72} autoComplete={authMode === 'login' ? 'current-password' : 'new-password'} />
          {authMode === 'register' && <label className="form-field"><span>I am joining as</span><select name="role" value={authForm.role} onChange={changeField(setAuthForm)}><option value="CANDIDATE">Job seeker</option><option value="RECRUITER">Recruiter</option></select></label>}
          <button className="button button-primary button-full" disabled={busy}>{busy ? 'Please wait…' : authMode === 'login' ? 'Sign in' : 'Create account'}</button>
          <p className="switch-auth">{authMode === 'login' ? 'New to TalentSync?' : 'Already have an account?'} <button type="button" onClick={() => { setAuthMode(authMode === 'login' ? 'register' : 'login'); setError(''); }}>{authMode === 'login' ? 'Create account' : 'Sign in'}</button></p>
        </form>
      </main>}

      {page === 'candidate-dashboard' && isCandidate && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">YOUR TALENTSYNC</span><h1>Welcome, {user.fullName?.split(' ')[0] || 'back'}.</h1><p>Your next step is closer than you think.</p></div><button className="button button-primary" onClick={() => navigate('jobs')}>Explore jobs</button></div>
        <div className="dashboard-stats"><StatCard value={applications.length} label="Applications submitted" icon="↗" /><StatCard value={applicationCounts.Shortlisted || 0} label="Shortlisted" icon="✦" /><StatCard value={interviews.length} label="Interviews scheduled" icon="◷" /></div>
        <div className="quick-links"><button onClick={() => navigate('applications')}><span>▤</span><div><b>Track your applications</b><small>See updates from the teams you’ve applied to</small></div><span>→</span></button><button onClick={() => navigate('profile')}><span>◎</span><div><b>Keep your profile current</b><small>Help recruiters get to know you</small></div><span>→</span></button></div>
        <div className="section-heading"><div><span className="eyebrow">RECENTLY POSTED</span><h2>Roles to explore</h2></div></div>
        <div className="job-results">{jobs.slice(0, 3).map((job) => <JobCard key={job.id} job={job} onOpen={openJob} />)}{jobs.length === 0 && <EmptyState title="No jobs are available right now" detail="Check back soon for new opportunities." action="Browse all jobs" onAction={() => navigate('jobs')} />}</div>
      </main>}

      {page === 'candidate-interviews' && isCandidate && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">YOUR NEXT CONVERSATION</span><h1>Interview schedule</h1><p>Review interview details for roles you’ve applied to.</p></div></div>
        <section className="interview-list">{interviews.length ? interviews.map((item) => <article className="interview-card" key={item.id}>
          <div className="calendar-date"><b>{item.interviewAt ? new Date(item.interviewAt).toLocaleDateString(undefined, { day: '2-digit' }) : '—'}</b><span>{item.interviewAt ? new Date(item.interviewAt).toLocaleDateString(undefined, { month: 'short' }) : ''}</span></div>
          <div className="interview-info"><h3>{item.title}</h3><p>{item.interviewMode} · {item.interviewAt ? new Date(item.interviewAt).toLocaleString() : 'Time not set'}</p><small>Status: {item.interviewStatus} · Stage: {item.stage}</small>{item.meetingLink && <a href={item.meetingLink} target="_blank" rel="noreferrer">Join meeting ↗</a>}{item.interviewLocation && <small>{item.interviewLocation}</small>}</div>
        </article>) : <EmptyState title="No interviews scheduled yet" detail="When a recruiter schedules an interview, its time and details will appear here." action="Browse jobs" onAction={() => navigate('jobs')} />}</section>
      </main>}

      {page === 'details' && <main className="content-wrap page-content">
        <button className="text-button back-button" onClick={() => navigate('jobs')}>← Back to roles</button>
        {!selectedJob ? <Loading text="Loading job details…" /> : <div className="details-layout">
          <article className="details-main">
            <div className="company-avatar large-avatar">{(selectedJob.companyName || 'T').slice(0, 1)}</div>
            <span className="eyebrow">{selectedJob.category || 'OPPORTUNITY'}{selectedJob.demoData && <span className="demo-badge">DEMO LISTING</span>}</span>
            <h1>{selectedJob.title}</h1><p className="details-company">{selectedJob.companyName} <span>·</span> {selectedJob.location}</p>
            <div className="job-tags"><Tag>{selectedJob.experienceLevel}</Tag><Tag>{selectedJob.employmentType}</Tag><Tag>{selectedJob.workMode}</Tag></div>
            <div className="detail-block"><h2>About the role</h2><p>{selectedJob.description}</p></div>
            <div className="detail-block"><h2>What you’ll do</h2><p>{selectedJob.responsibilities || 'Collaborate with the team to deliver meaningful work and support shared goals.'}</p></div>
            <div className="detail-block"><h2>Skills we’re looking for</h2><p>{selectedJob.requiredSkills || 'Role-related skills and a thoughtful approach to learning.'}</p></div>
            <div className="detail-block"><h2>Qualifications</h2><p>{selectedJob.qualifications || 'Relevant education or equivalent practical experience.'}</p></div>
          </article>
          <aside className="details-aside"><div className="apply-card">
            <span className="eyebrow">ROLE OVERVIEW</span><h2>{money(selectedJob.salaryMin)}{selectedJob.salaryMax ? ` – ${money(selectedJob.salaryMax).replace(' / year', '')}` : ''}</h2>
            <InfoRow label="Openings" value={selectedJob.openings || 'Not specified'} /><InfoRow label="Experience" value={selectedJob.experienceLevel || 'Not specified'} /><InfoRow label="Work mode" value={selectedJob.workMode || 'Not specified'} /><InfoRow label="Apply by" value={formatDate(selectedJob.applicationDeadline)} />
            {isCandidate ? <form onSubmit={submitApplication} className="apply-form">
              <label className="form-field"><span>Note to the recruiter</span><textarea rows="4" value={applicationForm.coverNote} onChange={(event) => setApplicationForm({ ...applicationForm, coverNote: event.target.value })} placeholder="Share why this role interests you…" /></label>
              <Field label="Resume link (optional)" type="url" value={applicationForm.resumeUrl} onChange={(event) => setApplicationForm({ ...applicationForm, resumeUrl: event.target.value })} placeholder="https://…" />
              <button className="button button-primary button-full" disabled={busy}>Apply for this role</button>
            </form> : <button className="button button-primary button-full" onClick={() => { setAuthMode('login'); navigate('auth'); }}>Sign in to apply</button>}
            <p className="recruiter-info">Posted by {selectedJob.recruiterName || selectedJob.recruiterEmail || 'TalentSync recruiter'} · {formatDate(selectedJob.postedAt)}</p>
          </div></aside>
        </div>}
      </main>}

      {page === 'applications' && isCandidate && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">YOUR JOB SEARCH</span><h1>My applications</h1><p>Keep track of every opportunity you’ve pursued.</p></div><div className="summary-pill">{applications.length} submitted</div></div>
        <div className="status-summary">{['Applied', 'Under Review', 'Shortlisted', 'Interview Scheduled'].map((status) => <div key={status}><span>{applicationCounts[status] || 0}</span><small>{status}</small></div>)}</div>
        <section className="application-list">{applications.length ? applications.map((application) => <article className="application-card" key={application.id}>
          <div className="company-avatar">{(application.applicantName || 'J').slice(0, 1)}</div>
          <div className="application-info"><h3>{application.jobTitle || `Application #${application.id}`}</h3><p>{application.companyName || `Job ID ${application.jobId}`}</p><small>Submitted {formatDate(application.createdAt)}</small></div>
          <StatusBadge status={application.status} />
          {['Applied', 'Under Review'].includes(application.status) && <button className="button button-outline button-small" onClick={() => withdrawApplication(application)}>Withdraw</button>}
        </article>) : <EmptyState title="Your next opportunity is out there" detail="When you apply to a role, you’ll be able to track its progress here." action="Browse jobs" onAction={() => navigate('jobs')} />}</section>
      </main>}

      {page === 'profile' && isCandidate && <main className="content-wrap page-content narrow-content">
        <div className="section-heading"><div><span className="eyebrow">YOUR PROFILE</span><h1>Tell your story</h1><p>Help recruiters understand what you bring to the team.</p></div></div>
        <form className="form-card profile-form" onSubmit={submitProfile}>
          <div className="form-grid"><Field label="Full name" name="fullName" value={profileForm.fullName} onChange={changeField(setProfileForm)} required /><Field label="Phone" name="phone" type="tel" value={profileForm.phone} onChange={changeField(setProfileForm)} /><Field label="Headline" name="headline" value={profileForm.headline} onChange={changeField(setProfileForm)} placeholder="e.g. Full-stack engineer" /><Field label="Location" name="location" value={profileForm.location} onChange={changeField(setProfileForm)} placeholder="City or remote" /></div>
          <label className="form-field"><span>Skills</span><textarea rows="3" name="skills" value={profileForm.skills} onChange={changeField(setProfileForm)} placeholder="Java, React, SQL…" /></label>
          <label className="form-field"><span>Experience summary</span><textarea rows="5" name="experienceSummary" value={profileForm.experienceSummary} onChange={changeField(setProfileForm)} placeholder="A short overview of your experience and interests" /></label>
          <Field label="Resume link (optional)" name="resumeUrl" type="url" value={profileForm.resumeUrl} onChange={changeField(setProfileForm)} placeholder="https://…" />
          <button className="button button-primary" disabled={busy}>{busy ? 'Saving…' : profile ? 'Save changes' : 'Create profile'}</button>
        </form>
      </main>}

      {page === 'dashboard' && isRecruiter && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">RECRUITER WORKSPACE</span><h1>Good work starts with good people.</h1><p>Manage your roles and keep candidate conversations moving.</p></div><button className="button button-primary" onClick={startCreateJob}>+ Post a job</button></div>
        <div className="dashboard-stats"><StatCard value={recruiterJobs.length} label="Active listings" icon="↗" /><StatCard value={applicantCount} label="Applicants across your jobs" icon="◎" /><StatCard value={interviews.length} label="Interviews scheduled" icon="◷" /></div>
        <div className="quick-links"><button onClick={() => navigate('recruiter')}><span>▤</span><div><b>Manage your jobs</b><small>Edit listings and review applicants</small></div><span>→</span></button><button onClick={() => navigate('interviews')}><span>◷</span><div><b>Interview calendar</b><small>Keep candidate conversations on track</small></div><span>→</span></button></div>
      </main>}

      {page === 'recruiter' && isRecruiter && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">RECRUITER WORKSPACE</span><h1>Your job listings</h1><p>Manage the roles you’ve published.</p></div><button className="button button-primary" onClick={startCreateJob}>+ Post a job</button></div>
        <section className="recruiter-jobs">{recruiterJobs.length ? recruiterJobs.map((job) => <article className="recruiter-job-card" key={job.id}>
          <div className="company-avatar">{(job.companyName || 'C').slice(0, 1)}</div><div className="recruiter-job-info"><h3>{job.title}</h3><p>{job.companyName} · {job.location}</p><small>{job.openings || 0} openings · Posted {formatDate(job.postedAt)}</small></div>
          <div className="job-manage-actions"><button className="button button-outline button-small" onClick={() => { setManagedJob(job); navigate('applicants'); }}>Applicants</button><button className="button button-outline button-small" onClick={() => startEditJob(job)}>Edit</button><button className="button button-danger button-small" onClick={() => deleteJob(job)}>Delete</button></div>
        </article>) : <EmptyState title="Your first role starts here" detail="Create a listing and start meeting candidates." action="Post a job" onAction={startCreateJob} />}</section>
      </main>}

      {page === 'job-form' && isRecruiter && <main className="content-wrap page-content narrow-content">
        <button className="text-button back-button" onClick={() => navigate('recruiter')}>← Back to your jobs</button>
        <div className="section-heading"><div><span className="eyebrow">RECRUITER WORKSPACE</span><h1>{editingJobId ? 'Edit job listing' : 'Create a job listing'}</h1><p>Give candidates a clear picture of the opportunity.</p></div></div>
        <form className="form-card job-form" onSubmit={submitJob}>
          <div className="form-grid"><Field label="Job title" name="title" value={jobForm.title} onChange={changeField(setJobForm)} required /><Field label="Company" name="companyName" value={jobForm.companyName} onChange={changeField(setJobForm)} required /><Field label="Location" name="location" value={jobForm.location} onChange={changeField(setJobForm)} required /><Field label="Recruiter name" name="recruiterName" value={jobForm.recruiterName} onChange={changeField(setJobForm)} /></div>
          <div className="form-grid">
            <SelectField label="Category" name="category" value={jobForm.category} onChange={changeField(setJobForm)} options={CATEGORIES} />
            <SelectField label="Experience" name="experienceLevel" value={jobForm.experienceLevel} onChange={changeField(setJobForm)} options={['Internship', 'Entry-level', 'Mid-level', 'Senior']} />
            <SelectField label="Employment type" name="employmentType" value={jobForm.employmentType} onChange={changeField(setJobForm)} options={['Full-time', 'Part-time', 'Contract', 'Internship']} />
            <SelectField label="Work mode" name="workMode" value={jobForm.workMode} onChange={changeField(setJobForm)} options={['Remote', 'Hybrid', 'On-site']} />
          </div>
          <div className="form-grid"><Field label="Minimum salary (annual INR)" name="salaryMin" type="number" min="0" value={jobForm.salaryMin} onChange={changeField(setJobForm)} /><Field label="Maximum salary (annual INR)" name="salaryMax" type="number" min="0" value={jobForm.salaryMax} onChange={changeField(setJobForm)} /><Field label="Openings" name="openings" type="number" min="1" value={jobForm.openings} onChange={changeField(setJobForm)} required /><Field label="Application deadline" name="applicationDeadline" type="date" value={jobForm.applicationDeadline} onChange={changeField(setJobForm)} /></div>
          <TextAreaField label="Job description" name="description" rows={5} value={jobForm.description} onChange={changeField(setJobForm)} required />
          <TextAreaField label="Responsibilities" name="responsibilities" rows={4} value={jobForm.responsibilities} onChange={changeField(setJobForm)} />
          <TextAreaField label="Required skills" name="requiredSkills" rows={3} value={jobForm.requiredSkills} onChange={changeField(setJobForm)} />
          <TextAreaField label="Qualifications" name="qualifications" rows={3} value={jobForm.qualifications} onChange={changeField(setJobForm)} />
          <div className="form-actions"><button type="button" className="button button-outline" onClick={() => navigate('recruiter')}>Cancel</button><button className="button button-primary" disabled={busy}>{busy ? 'Saving…' : editingJobId ? 'Save changes' : 'Publish listing'}</button></div>
        </form>
      </main>}

      {page === 'applicants' && isRecruiter && <main className="content-wrap page-content">
        <button className="text-button back-button" onClick={() => navigate('recruiter')}>← Back to your jobs</button>
        <div className="section-heading"><div><span className="eyebrow">CANDIDATE PIPELINE</span><h1>{managedJob?.title || 'Applicants'}</h1><p>{managedJob?.companyName} · Review applicants and move candidates through your process.</p></div></div>
        <section className="application-list">{applicants.length ? applicants.map((application) => <article className="applicant-card" key={application.id}>
          <div className="company-avatar">{(application.applicantName || application.applicantEmail || 'C').slice(0, 1)}</div><div className="application-info"><h3>{application.applicantName || 'Candidate'}</h3><p>{application.jobTitle || `Job ID ${application.jobId}`} · {application.applicantEmail} · Applied {formatDate(application.createdAt)}</p><small>{application.coverNote || 'No cover note provided.'}</small>{application.resumeUrl && <a className="resume-link" href={application.resumeUrl} target="_blank" rel="noreferrer">View resume ↗</a>}</div>
          <button className="button button-outline button-small" onClick={() => openApplicantProfile(application.applicantEmail)}>View profile</button>
          <select aria-label={`Update status for ${application.applicantEmail}`} value={application.status} onChange={(event) => updateApplicationStatus(application, event.target.value)}>{APPLICATION_STATUSES.map((status) => <option key={status}>{status}</option>)}</select>
          <button className="button button-quiet button-small" onClick={() => { setEditingInterviewId(null); setInterviewForm({ applicationId: application.id, interviewAt: '', mode: 'Remote', location: '', meetingLink: '', title: `Interview: ${application.applicantName || application.applicantEmail}`, department: '', notes: '', interviewType: 'Technical' }); navigate('interviews'); }}>Schedule interview</button>
        </article>) : <EmptyState title="No applications yet" detail="Applications for this role will show up here." />}</section>
      </main>}

      {page === 'applicant-profile' && isRecruiter && profile && <main className="content-wrap page-content narrow-content">
        <button className="text-button back-button" onClick={() => navigate('applicants')}>← Back to applicants</button>
        <section className="form-card public-profile"><span className="eyebrow">CANDIDATE PROFILE</span><div className="profile-avatar">{(profile.fullName || 'C').slice(0, 1)}</div><h1>{profile.fullName}</h1><p className="muted">{profile.headline}</p><InfoRow label="Email" value={profile.email} /><InfoRow label="Phone" value={profile.phone || 'Not provided'} /><InfoRow label="Location" value={profile.location || 'Not provided'} /><div className="detail-block"><h2>Skills</h2><p>{profile.skills || 'Not provided'}</p></div><div className="detail-block"><h2>Experience</h2><p>{profile.experienceSummary || 'Not provided'}</p></div>{profile.resumeUrl && <a className="button button-outline" href={profile.resumeUrl} target="_blank" rel="noreferrer">Open resume ↗</a>}</section>
      </main>}

      {page === 'interviews' && isRecruiter && <main className="content-wrap page-content">
        <div className="section-heading"><div><span className="eyebrow">RECRUITER WORKSPACE</span><h1>Interview management</h1><p>Plan thoughtful conversations and keep candidates informed.</p></div></div>
        <div className="interview-layout">
          <form className="form-card interview-form" onSubmit={scheduleInterview}><h2>Schedule an interview</h2><p className="muted">Choose an existing application from your applicant list.</p>
            <label className="form-field"><span>Application</span><select name="applicationId" value={interviewForm.applicationId} onChange={changeField(setInterviewForm)} required disabled={recruiterApplicationsLoading || editingInterviewId !== null || recruiterApplications.length === 0}>
              <option value="">{recruiterApplicationsLoading ? 'Loading applications…' : 'Select an application'}</option>
              {recruiterApplications.map((application) => <option key={application.id} value={application.id}>
                #{application.id} · {application.jobTitle || `Job ${application.jobId}`} · {application.applicantName || application.applicantEmail}
              </option>)}
            </select></label>
            {recruiterApplications.length === 0 && !recruiterApplicationsLoading && editingInterviewId === null && <p className="muted">No applications are available to schedule yet.</p>}
            <Field label="Interview title" name="title" value={interviewForm.title} onChange={changeField(setInterviewForm)} placeholder="e.g. Technical interview" />
            <SelectField label="Interview type" name="interviewType" value={interviewForm.interviewType} onChange={changeField(setInterviewForm)} options={['Technical', 'HR', 'Managerial', 'Other']} />
            <div className="form-grid"><Field label="Date and time" name="interviewAt" type="datetime-local" value={interviewForm.interviewAt} onChange={changeField(setInterviewForm)} required /><SelectField label="Mode" name="mode" value={interviewForm.mode} onChange={changeField(setInterviewForm)} options={['Remote', 'Hybrid', 'On-site']} /></div>
            {interviewForm.mode !== 'Remote' && <Field label="Location" name="location" value={interviewForm.location} onChange={changeField(setInterviewForm)} required={interviewForm.mode === 'On-site'} />}
            {interviewForm.mode !== 'On-site' && <Field label="Meeting link" name="meetingLink" type="url" value={interviewForm.meetingLink} onChange={changeField(setInterviewForm)} required={interviewForm.mode === 'Remote'} />}
            <Field label="Department" name="department" value={interviewForm.department} onChange={changeField(setInterviewForm)} />
            <TextAreaField label="Notes" name="notes" rows={3} value={interviewForm.notes} onChange={changeField(setInterviewForm)} />
            <button className="button button-primary button-full" disabled={busy || recruiterApplicationsLoading || (editingInterviewId === null && recruiterApplications.length === 0)}>{busy ? 'Saving…' : editingInterviewId ? 'Save new time' : 'Schedule interview'}</button>
            {editingInterviewId !== null && <button type="button" className="button button-outline button-full" onClick={() => { setEditingInterviewId(null); setInterviewForm({ applicationId: '', interviewAt: '', mode: 'Remote', location: '', meetingLink: '', title: '', department: '', notes: '', interviewType: 'Technical' }); }}>Cancel reschedule</button>}
          </form>
          <section className="interview-list"><h2>Upcoming and past interviews</h2>{interviews.length ? interviews.map((item) => <article className="interview-card" key={item.id}>
            <div className="calendar-date"><b>{item.interviewAt ? new Date(item.interviewAt).toLocaleDateString(undefined, { day: '2-digit' }) : '—'}</b><span>{item.interviewAt ? new Date(item.interviewAt).toLocaleDateString(undefined, { month: 'short' }) : ''}</span></div><div className="interview-info"><h3>{item.title}</h3><p>{item.candidateEmail} · {item.interviewMode} · {item.interviewAt ? new Date(item.interviewAt).toLocaleString() : 'Time not set'}</p>{item.meetingLink && <a href={item.meetingLink} target="_blank" rel="noreferrer">Join meeting ↗</a>}{item.interviewLocation && <small>{item.interviewLocation}</small>}</div><select aria-label="Interview status" value={item.interviewStatus} onChange={(event) => updateInterviewStatus(item, event.target.value)}>{['Scheduled', 'Completed', 'Cancelled', 'No Show'].map((status) => <option key={status}>{status}</option>)}</select>
            <button className="button button-outline button-small" onClick={() => { setEditingInterviewId(item.id); setInterviewForm({ applicationId: item.applicationId, interviewAt: item.interviewAt || '', mode: item.interviewMode || 'Remote', location: item.interviewLocation || '', meetingLink: item.meetingLink || '', title: item.title || '', department: item.department || '', notes: item.description || '', interviewType: item.interviewType || 'Other' }); window.scrollTo({ top: 0, behavior: 'smooth' }); }}>Reschedule</button>
          </article>) : <EmptyState title="No interviews scheduled" detail="When you schedule an interview, it will appear here." />}</section>
        </div>
      </main>}

      {((isRecruiter && ['dashboard', 'recruiter', 'job-form', 'applicants', 'applicant-profile', 'interviews'].includes(page)) || (isCandidate && ['candidate-dashboard', 'applications', 'candidate-interviews', 'profile'].includes(page))) === false
        && !['jobs', 'auth', 'details'].includes(page) && <main className="content-wrap page-content"><EmptyState title="This area is for signed-in members" detail="Sign in to access your workspace." action="Sign in" onAction={() => { setAuthMode('login'); navigate('auth'); }} /></main>}

      <footer className="site-footer"><div className="footer-brand"><span className="brand-mark">T</span><b>Talent<span className="brand-accent">Sync</span></b></div><span>Good people. Meaningful work.</span><span>© {new Date().getFullYear()} TalentSync · Fictional sample listings are marked.</span></footer>
    </div>
  );
}

function Field({ label, name, value, onChange, type = 'text', ...props }) {
  return <label className="form-field"><span>{label}</span><input name={name} type={type} value={value ?? ''} onChange={onChange} {...props} /></label>;
}

function TextAreaField({ label, name, value, onChange, rows = 4, ...props }) {
  return <label className="form-field"><span>{label}</span><textarea name={name} rows={rows} value={value ?? ''} onChange={onChange} {...props} /></label>;
}

function SelectField({ label, name, value, onChange, options }) {
  return <label className="form-field"><span>{label}</span><select name={name} value={value} onChange={onChange}>{options.map((option) => <option key={option}>{option}</option>)}</select></label>;
}

function FilterSelect({ label, name, value, onChange, options }) {
  return <label className="filter-label">{label}<select name={name} value={value} onChange={onChange}><option value="">Any</option>{options.map((option) => <option key={option}>{option}</option>)}</select></label>;
}

function JobCard({ job, onOpen }) {
  return <article className="job-card">
    <div className="job-card-top"><div className="company-avatar">{(job.companyName || 'C').slice(0, 1)}</div><div className="job-card-meta"><span>{job.companyName}</span><small>{job.location}</small></div>{job.demoData && <span className="demo-badge">SAMPLE</span>}</div>
    <button className="job-title-button" onClick={() => onOpen(job)}><h3>{job.title}</h3></button>
    <div className="job-tags"><Tag>{job.experienceLevel}</Tag><Tag>{job.employmentType}</Tag><Tag>{job.workMode}</Tag></div>
    <p className="job-excerpt">{job.description}</p>
    <div className="job-card-bottom"><span className="job-salary">{money(job.salaryMin)}{job.salaryMax ? ` – ${money(job.salaryMax).replace(' / year', '')}` : ''}</span><button className="text-button" onClick={() => onOpen(job)}>View details <span>→</span></button></div>
  </article>;
}

function Tag({ children }) {
  return children ? <span className="tag">{children}</span> : null;
}

function StatusBadge({ status }) {
  return <span className={`status-badge status-${(status || 'applied').toLowerCase().replaceAll(' ', '-')}`}>{status}</span>;
}

function InfoRow({ label, value }) {
  return <div className="info-row"><span>{label}</span><b>{value}</b></div>;
}

function StatCard({ value, label, icon }) {
  return <article className="stat-card"><span className="stat-icon">{icon}</span><b>{value}</b><span>{label}</span></article>;
}

function Loading({ text }) {
  return <div className="loading-state"><span className="spinner" />{text}</div>;
}

function EmptyState({ title, detail, action, onAction }) {
  return <div className="empty-state"><span className="empty-icon">✳</span><h3>{title}</h3><p>{detail}</p>{action && <button className="button button-primary button-small" onClick={onAction}>{action}</button>}</div>;
}

export default App;
