import { ExternalLink, Mail, ShieldCheck, Wrench } from "lucide-react";

import PublicLegalLayout from "@/components/PublicLegalLayout";

export default function SupportPage() {
  return (
    <PublicLegalLayout
      eyebrow="Help & Support"
      title="PlacePrep Support"
      summary="Get help with your PlacePrep account, Android companion app, OAuth/MCP connectors for ChatGPT and Claude, or privacy and data-deletion requests."
    >
      <section className="grid gap-4 sm:grid-cols-2">
        <div className="rounded-2xl border border-white/[0.08] bg-[#121215] p-6">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#E11D48]/30 bg-[#E11D48]/10 text-[#FB7185]">
            <Mail className="h-5 w-5" />
          </div>
          <h2 className="mt-4">Email Support</h2>
          <p>
            For account issues, OAuth/MCP connection help, privacy inquiries, or data deletion
            requests, email us directly:
          </p>
          <p className="mt-3">
            <a href="mailto:support@mvdev.in">support@mvdev.in</a>
          </p>
        </div>

        <div className="rounded-2xl border border-white/[0.08] bg-[#121215] p-6">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-white/[0.12] bg-white/[0.04] text-[#F3F0EF]">
            <Wrench className="h-5 w-5" />
          </div>
          <h2 className="mt-4">MCP Technical Reference</h2>
          <p>
            Review all 19 PlacePrep MCP tools, required OAuth scopes, tool annotations, and sample
            prompts for ChatGPT and Claude:
          </p>
          <p className="mt-3">
            <a
              href="https://placeprep-production-cc7278c1.up.railway.app/docs/mcp/tools.md"
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1.5"
            >
              View MCP Tools Docs
              <ExternalLink className="h-3.5 w-3.5" />
            </a>
          </p>
        </div>
      </section>

      <section>
        <h2>Common Troubleshooting</h2>
        <ul>
          <li>
            <strong className="text-[#F3F0EF]">AI connector asks to reconnect:</strong> PlacePrep
            access tokens expire after 1 hour. Clients that support refresh tokens rotate them
            automatically. If a connection becomes stale, remove and re-authorize the connector
            inside ChatGPT or Claude.
          </li>
          <li>
            <strong className="text-[#F3F0EF]">Permission / scope denied on a tool:</strong> Make
            sure you approved the required scope (<code>placeprep.tasks.write</code> for creating,
            updating, or deleting tasks, or <code>placeprep.progress.read</code> for plans and
            analytics) during OAuth consent.
          </li>
          <li>
            <strong className="text-[#F3F0EF]">Deleting or exporting your data:</strong> Email{" "}
            <a href="mailto:support@mvdev.in">support@mvdev.in</a> from your registered account
            email with the subject line <em>PlacePrep Data Request</em>.
          </li>
        </ul>
      </section>

      <section className="rounded-2xl border border-white/[0.08] bg-[#121215] p-6">
        <div className="flex items-start gap-3">
          <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-[#34D399]" />
          <div>
            <h2>Security Disclosures</h2>
            <p>
              If you discover a security issue in PlacePrep&apos;s web app, Android app, OAuth
              server, or MCP endpoint, please email{" "}
              <a href="mailto:support@mvdev.in">support@mvdev.in</a> with reproduction details
              before public disclosure. Never include real user passwords or tokens in your report.
            </p>
          </div>
        </div>
      </section>
    </PublicLegalLayout>
  );
}
