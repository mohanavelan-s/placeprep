import PublicLegalLayout from "@/components/PublicLegalLayout";

export default function PrivacyPolicyPage() {
  return (
    <PublicLegalLayout
      eyebrow="Legal & Data Protection"
      title="Privacy Policy"
      summary="How PlacePrep collects, uses, secures, and lets you delete your personal data across our web workspace, Android companion app, and OAuth-connected MCP integration."
    >
      <section>
        <h2>1. Who We Are</h2>
        <p>
          PlacePrep (operated at <a href="https://mvdev.in">mvdev.in</a> and{" "}
          <a href="https://placeprep-nine.vercel.app">placeprep-nine.vercel.app</a>) is a placement
          preparation platform that helps students plan roadmaps, track tasks, practice coding and SQL,
          take assessments, reflect on daily progress, and optionally connect external AI assistants
          using the Model Context Protocol (MCP).
        </p>
      </section>

      <section>
        <h2>2. Data We Collect</h2>
        <ul>
          <li>
            <strong className="text-[#F3F0EF]">Account &amp; Profile Data:</strong> Name, username,
            email address, hashed password (if not using Google Sign-In), target role, placement
            date, timezone, and optional profile links (such as GitHub or LeetCode URLs).
          </li>
          <li>
            <strong className="text-[#F3F0EF]">Preparation &amp; Activity Data:</strong> Tasks,
            categories, priorities, schedules, completion times, Prep Architect roadmaps, daily
            reflection logs (hours studied, focus minutes, mood, energy, wins, blockers),
            assessment responses, skill mastery signals, coding submissions, job applications, and
            interview session notes.
          </li>
          <li>
            <strong className="text-[#F3F0EF]">Uploaded Media &amp; Resumes:</strong> Files you
            choose to upload (such as PDF resumes) for analysis and storage.
          </li>
          <li>
            <strong className="text-[#F3F0EF]">Notification &amp; Device Data:</strong> Notification
            preferences, browser Web Push subscription keys, and Firebase Cloud Messaging (FCM)
            device tokens when you opt in to reminders.
          </li>
          <li>
            <strong className="text-[#F3F0EF]">OAuth &amp; MCP Connector Metadata:</strong> Client
            identifier, approved scopes, authorization timestamps, and hashed access/refresh tokens
            when you explicitly authorize an external AI host such as ChatGPT, Claude, or Cursor.
          </li>
        </ul>
      </section>

      <section>
        <h2>3. How External AI Connectors (MCP) Access Your Data</h2>
        <p>
          External AI tools can access PlacePrep data <strong>only</strong> after you explicitly sign
          in and approve requested OAuth 2.1 scopes (with PKCE S256). We never grant an AI connector
          access to your password, payment details, or another student&apos;s workspace.
        </p>
        <ul>
          <li>
            Every tool call is strictly scoped to your authenticated account ID and approved scopes.
          </li>
          <li>
            Read tools return only your profile metrics, progress summaries, tasks, plans, daily
            logs, or notification preferences.
          </li>
          <li>
            Write and delete tools require write scope (<code>placeprep.tasks.write</code> or{" "}
            <code>placeprep.all</code>) and execute only on items you own.
          </li>
          <li>
            Access tokens expire after 1 hour; refresh tokens rotate on every use. You can disconnect
            and revoke tokens at any time by revoking the connector in your AI client or contacting
            support.
          </li>
        </ul>
        <p className="mt-3">
          When you ask an external AI host (such as OpenAI ChatGPT or Anthropic Claude) to call a
          PlacePrep tool, the data returned to that tool call is processed under that AI host&apos;s
          own privacy policy and workspace settings.
        </p>
      </section>

      <section>
        <h2>4. How We Use Your Data</h2>
        <ul>
          <li>Provide, personalize, and synchronize your placement preparation workspace.</li>
          <li>Generate roadmaps, readiness estimates, hints, and feedback you request.</li>
          <li>Send optional study reminders and test notifications you enable.</li>
          <li>Protect accounts, prevent abuse, and enforce strict per-user data isolation.</li>
          <li>
            We do <strong className="text-[#F3F0EF]">not</strong> sell your personal data or use it
            for third-party advertising.
          </li>
        </ul>
      </section>

      <section>
        <h2>5. Infrastructure &amp; Service Providers</h2>
        <p>We rely on the following infrastructure providers solely to operate PlacePrep:</p>
        <ul>
          <li><strong className="text-[#F3F0EF]">Supabase (PostgreSQL):</strong> Primary database storage.</li>
          <li><strong className="text-[#F3F0EF]">Railway &amp; Vercel:</strong> Backend API and web frontend hosting.</li>
          <li><strong className="text-[#F3F0EF]">Google Sign-In / OAuth:</strong> Optional federated authentication.</li>
          <li><strong className="text-[#F3F0EF]">OpenRouter / Google Gemini APIs:</strong> AI coaching and roadmap features when invoked.</li>
          <li><strong className="text-[#F3F0EF]">Judge0:</strong> Remote code execution for Coding Lab submissions.</li>
          <li><strong className="text-[#F3F0EF]">Cloudinary:</strong> Resume/media and APK asset hosting.</li>
          <li><strong className="text-[#F3F0EF]">Resend &amp; Firebase Cloud Messaging:</strong> Email and push notifications when enabled.</li>
          <li><strong className="text-[#F3F0EF]">Razorpay:</strong> Payment processing for optional paid plans.</li>
        </ul>
      </section>

      <section>
        <h2>6. Security</h2>
        <p>
          All traffic is served over HTTPS/TLS. Passwords are hashed using bcrypt. Internal web
          sessions and OAuth MCP tokens are strictly separated (RS256 OAuth tokens are required for{" "}
          <code>/mcp</code>; internal HS256 JWTs are rejected). OAuth access and refresh tokens are
          stored in the database only as SHA-256 hashes.
        </p>
      </section>

      <section>
        <h2>7. Data Retention &amp; Your Rights</h2>
        <p>
          We retain your account and preparation records for as long as your account remains active.
          Authorization codes expire within 10 minutes, access tokens expire within 1 hour, and
          refresh tokens expire within 30 days (or earlier upon rotation/revocation).
        </p>
        <p className="mt-3">
          You may request export, correction, revocation of connected OAuth clients, or complete
          deletion of your account and associated data by contacting us via our{" "}
          <a href="/support">Support page</a> or emailing{" "}
          <a href="mailto:support@mvdev.in">support@mvdev.in</a>. We aim to respond and fulfill
          verified deletion requests within 30 days.
        </p>
      </section>
    </PublicLegalLayout>
  );
}
