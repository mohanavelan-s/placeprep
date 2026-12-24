import PublicLegalLayout from "@/components/PublicLegalLayout";

export default function TermsOfServicePage() {
  return (
    <PublicLegalLayout
      eyebrow="Legal Terms"
      title="Terms of Service"
      summary="The terms governing your use of PlacePrep's web application, Android companion app, APIs, and OAuth-protected MCP connector."
    >
      <section>
        <h2>1. Acceptance of Terms</h2>
        <p>
          By creating a PlacePrep account, accessing our web or Android applications, or authorizing
          an external AI host through the PlacePrep MCP server, you agree to these Terms of Service
          and our <a href="/privacy">Privacy Policy</a>.
        </p>
      </section>

      <section>
        <h2>2. Account Responsibility</h2>
        <ul>
          <li>You are responsible for maintaining the confidentiality of your credentials and active devices.</li>
          <li>You must provide accurate information when registering and notify us promptly if you suspect unauthorized access.</li>
          <li>When connecting an external AI assistant (such as ChatGPT or Claude) via OAuth, you are responsible for reviewing the requested scopes before approving access.</li>
        </ul>
      </section>

      <section>
        <h2>3. Acceptable Use</h2>
        <p>You agree not to:</p>
        <ul>
          <li>Attempt to access, modify, or delete another user&apos;s data or bypass authentication/scope checks.</li>
          <li>Abuse, overload, scrape, or run automated Denial-of-Service attacks against PlacePrep APIs, OAuth endpoints, or <code>/mcp</code>.</li>
          <li>Use the Coding Lab execution environment for malicious payloads, network scanning, or unauthorized resource consumption.</li>
          <li>Misrepresent PlacePrep as an official hiring partner or claim AI-generated preparation guidance guarantees employment.</li>
        </ul>
      </section>

      <section>
        <h2>4. AI-Generated Content &amp; External MCP Hosts</h2>
        <p>
          Roadmaps, interview feedback, hints, and readiness insights are generated to support your
          study workflow and may occasionally be incomplete or inaccurate. Always verify critical
          technical concepts independently. When you connect PlacePrep to a third-party AI host via
          MCP, actions initiated by that AI host (including creating, updating, or deleting tasks)
          are treated as actions authorized by you.
        </p>
      </section>

      <section>
        <h2>5. Intellectual Property &amp; Your Content</h2>
        <p>
          You retain ownership of the notes, resumes, reflections, tasks, and code submissions you
          store in PlacePrep. You grant us a limited license solely to host, process, and display
          that content to provide the service to you. The PlacePrep name, branding, and application
          software remain the property of PlacePrep.
        </p>
      </section>

      <section>
        <h2>6. Service Availability &amp; Disclaimers</h2>
        <p>
          PlacePrep is provided &ldquo;as is&rdquo; without warranties of uninterrupted availability,
          placement outcomes, or fitness for a particular purpose. We may update, rate-limit, or
          discontinue features, APIs, or MCP tools as needed for security, stability, or product
          evolution.
        </p>
      </section>

      <section>
        <h2>7. Termination</h2>
        <p>
          You may stop using PlacePrep and request account deletion at any time. We may suspend or
          terminate accounts that violate these Terms or threaten platform security.
        </p>
      </section>

      <section>
        <h2>8. Contact</h2>
        <p>
          Questions regarding these Terms can be sent to{" "}
          <a href="mailto:support@mvdev.in">support@mvdev.in</a> or submitted via our{" "}
          <a href="/support">Support page</a>.
        </p>
      </section>
    </PublicLegalLayout>
  );
}
