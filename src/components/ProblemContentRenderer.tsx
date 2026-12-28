import React from "react";
import { Database, Table as TableIcon } from "lucide-react";

const SQL_TYPES = new Set([
  "int",
  "integer",
  "smallint",
  "bigint",
  "tinyint",
  "varchar",
  "char",
  "text",
  "string",
  "date",
  "datetime",
  "timestamp",
  "time",
  "year",
  "decimal",
  "numeric",
  "float",
  "double",
  "real",
  "boolean",
  "bool",
  "enum",
  "json",
  "blob",
]);

interface TableBlockData {
  type: "table";
  title?: string | null;
  header: string[];
  rows: string[][];
}

interface TextBlockData {
  type: "text";
  content: string;
}

type BlockData = TableBlockData | TextBlockData;

/**
 * Clean residual HTML entities, escaped whitespace sequences, stray markdown fences,
 * and orphaned horizontal-rule dashes from externally fetched LeetCode problem text.
 * Preserves ASCII SQL table borders (`+---+---` and `| col | col |`).
 */
export function sanitizeProblemText(raw: string): string {
  if (!raw) return "";
  let s = String(raw);

  // Decode escaped literal whitespace sequences
  s = s
    .replace(/\\r\\n/g, "\n")
    .replace(/\\n/g, "\n")
    .replace(/\\t/g, "  ")
    .replace(/\r\n/g, "\n")
    .replace(/\r/g, "\n")
    .replace(/\u00A0/g, " ");

  // Decode common & numeric HTML entities
  s = s
    .replace(/&nbsp;|&#160;/gi, " ")
    .replace(/&quot;|&#34;/gi, '"')
    .replace(/&apos;|&#39;|&#x27;/gi, "'")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&le;/gi, "<=")
    .replace(/&ge;/gi, ">=")
    .replace(/&ne;/gi, "!=")
    .replace(/&minus;/gi, "-")
    .replace(/&ndash;/gi, "-")
    .replace(/&mdash;/gi, " - ")
    .replace(/&times;/gi, "x")
    .replace(/&middot;/gi, "*")
    .replace(/&bull;/gi, "•")
    .replace(/&hellip;/gi, "...")
    .replace(/&sup2;/gi, "^2")
    .replace(/&sup3;/gi, "^3")
    .replace(/&amp;/gi, "&")
    .replace(/&#(\d+);/g, (_, code) => {
      const cp = Number(code);
      return Number.isFinite(cp) ? String.fromCodePoint(cp) : "";
    })
    .replace(/&#x([0-9a-f]+);/gi, (_, hex) => {
      const cp = parseInt(hex, 16);
      return Number.isFinite(cp) ? String.fromCodePoint(cp) : "";
    });

  // Strip stray HTML tags if any leaked through
  s = s
    .replace(/<sup>\s*(.*?)\s*<\/sup>/gi, "^$1")
    .replace(/<sub>\s*(.*?)\s*<\/sub>/gi, "_$1")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<li[^>]*>/gi, "\n• ")
    .replace(/<\/(?:p|div|li|ul|ol|blockquote|pre|h[1-6])>/gi, "\n")
    .replace(/<[^>]+>/g, "");

  // Strip stray markdown code fences and bold/italic markers outside tables
  const cleanedLines = s.split("\n").map((line) => {
    const trimmed = line.trim();
    // Preserve SQL table borders & rows verbatim
    if (/^\+[-+:=]+\+$/.test(trimmed) || /^\|.*\|$/.test(trimmed)) {
      return line;
    }
    // Remove stray horizontal rules / lone dashes / fences
    if (/^```[a-z]*$/i.test(trimmed) || /^[-—–*]{2,}$/.test(trimmed) || trimmed === "-") {
      return "";
    }
    // Remove leftover inline ** or `` wrappers around words without damaging math expressions
    return line
      .replace(/\*\*(.+?)\*\*/g, "$1")
      .replace(/`([^`\n]+)`/g, "$1")
      .replace(/[ \t]{2,}/g, " ")
      .trimEnd();
  });

  return cleanedLines
    .join("\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function parseTableBlock(lines: string[]): { header: string[]; rows: string[][] } | null {
  const tableLines = lines.filter((l) => l.includes("|") && !/^\s*[+\-:=|]+\s*$/.test(l));
  if (tableLines.length < 1) return null;

  const parseRow = (l: string) =>
    l
      .split("|")
      .slice(1, -1)
      .map((c) => c.trim());

  const header = parseRow(tableLines[0]);
  if (!header.length || header.every((h) => !h)) return null;

  const rows: string[][] = [];
  for (let i = 1; i < tableLines.length; i++) {
    const row = parseRow(tableLines[i]);
    if (row.length) {
      rows.push(row);
    }
  }

  return { header, rows };
}

export function segmentProblemContent(content: string): BlockData[] {
  const cleaned = sanitizeProblemText(content);
  if (!cleaned) return [];
  const lines = cleaned.split("\n");
  const blocks: BlockData[] = [];
  let currentText: string[] = [];
  let currentTable: string[] = [];
  let tableTitle: string | null = null;

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const isBorder = /^\s*\+[-+:=]+\+\s*$/.test(line) || /^\s*\|[-|:=]+\|\s*$/.test(line);
    const isTableRow = /^\s*\|.*\|\s*$/.test(line);

    if (isBorder || isTableRow) {
      if (currentTable.length === 0 && currentText.length > 0) {
        const lastLine = currentText[currentText.length - 1].trim();
        if (/^(table:?|input:?|output:?|explanation:?|[a-z0-9_]+\s+table:?)/i.test(lastLine)) {
          tableTitle = currentText.pop()?.trim() || null;
        }
      }
      if (currentText.length > 0) {
        const textStr = currentText.join("\n").trim();
        if (textStr) {
          blocks.push({ type: "text", content: textStr });
        }
        currentText = [];
      }
      currentTable.push(line);
    } else {
      if (currentTable.length > 0) {
        const parsed = parseTableBlock(currentTable);
        if (parsed) {
          blocks.push({ type: "table", title: tableTitle, ...parsed });
        } else {
          blocks.push({ type: "text", content: currentTable.join("\n") });
        }
        currentTable = [];
        tableTitle = null;
      }
      currentText.push(line);
    }
  }

  if (currentTable.length > 0) {
    const parsed = parseTableBlock(currentTable);
    if (parsed) {
      blocks.push({ type: "table", title: tableTitle, ...parsed });
    } else {
      blocks.push({ type: "text", content: currentTable.join("\n") });
    }
  }

  if (currentText.length > 0) {
    const trimmed = currentText.join("\n").trim();
    if (trimmed) {
      blocks.push({ type: "text", content: trimmed });
    }
  }

  return blocks;
}

export function SqlTableCard({
  title,
  header,
  rows,
}: {
  title?: string | null;
  header: string[];
  rows: string[][];
}) {
  const isSchema = header.some((h) => /column|type/i.test(h));

  return (
    <div className="my-3 overflow-hidden rounded-xl border border-white/[0.08] bg-[#121215]">
      {title && (
        <div className="flex items-center gap-2 border-b border-white/[0.07] bg-white/[0.02] px-3.5 py-2">
          {isSchema ? (
            <Database className="h-3.5 w-3.5 text-primary/85" />
          ) : (
            <TableIcon className="h-3.5 w-3.5 text-zinc-400" />
          )}
          <span className="font-mono text-xs font-semibold text-[#F3EBDD] tracking-wide">
            {title}
          </span>
        </div>
      )}
      <div className="overflow-x-auto">
        <table className="w-full text-left font-mono text-xs">
          <thead>
            <tr className="border-b border-white/[0.07] bg-[#09090B]/60 text-zinc-400">
              {header.map((col, index) => (
                <th
                  key={`${col}-${index}`}
                  className="px-3.5 py-2 font-semibold tracking-wider text-zinc-200 uppercase text-[11px]"
                >
                  {col}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-white/[0.05]">
            {rows.map((row, rIdx) => (
              <tr key={rIdx} className="transition-colors hover:bg-white/[0.025]">
                {row.map((cell, cIdx) => {
                  const lower = cell.toLowerCase().trim();
                  const isType = SQL_TYPES.has(lower);
                  const isNull = lower === "null";

                  return (
                    <td key={cIdx} className="px-3.5 py-2 text-[#F3EBDD]/85 whitespace-nowrap">
                      {isType ? (
                        <span className="inline-block rounded border border-primary/30 bg-primary/10 px-1.5 py-0.5 text-[11px] font-medium text-rose-200">
                          {cell}
                        </span>
                      ) : isNull ? (
                        <span className="italic text-zinc-500">null</span>
                      ) : (
                        <span>{cell}</span>
                      )}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function renderFormattedLines(text: string) {
  const lines = text.split("\n");
  return (
    <div className="space-y-1.5">
      {lines.map((line, i) => {
        const trimmed = line.trim();
        if (!trimmed) {
          return <div key={i} className="h-1.5" />;
        }
        const labelMatch = trimmed.match(/^(Input|Output|Explanation|Follow-up|Note):\s*(.*)$/i);
        if (labelMatch) {
          return (
            <p key={i} className="leading-6 text-[13px] text-[#F3EBDD]/88">
              <span className="font-semibold text-[#F3EBDD] mr-1.5">{labelMatch[1]}:</span>
              <span className={/^(Input|Output)$/i.test(labelMatch[1]) ? "font-mono text-zinc-200" : "text-zinc-300"}>
                {labelMatch[2]}
              </span>
            </p>
          );
        }
        if (trimmed.startsWith("• ")) {
          return (
            <p key={i} className="pl-3 leading-6 text-[13px] text-zinc-300 relative before:content-['•'] before:absolute before:left-0 before:text-primary">
              {trimmed.slice(2)}
            </p>
          );
        }
        return (
          <p key={i} className="leading-6 text-[13.5px] text-[#F3EBDD]/86">
            {line}
          </p>
        );
      })}
    </div>
  );
}

export function ProblemContentRenderer({
  content,
  className = "",
}: {
  content: string;
  className?: string;
}) {
  const blocks = React.useMemo(() => segmentProblemContent(content), [content]);

  if (!blocks.length) {
    return null;
  }

  return (
    <div className={`space-y-3 font-sans text-sm leading-6 text-[#F3EBDD]/88 ${className}`}>
      {blocks.map((block, idx) => {
        if (block.type === "table") {
          return (
            <SqlTableCard
              key={idx}
              title={block.title}
              header={block.header}
              rows={block.rows}
            />
          );
        }

        return <div key={idx}>{renderFormattedLines(block.content)}</div>;
      })}
    </div>
  );
}

export function FormattedTestCaseData({
  value,
  fallback = "No data",
}: {
  value?: string | null;
  fallback?: string;
}) {
  const str = sanitizeProblemText(String(value || ""));
  if (!str) {
    return <span className="text-zinc-500">{fallback}</span>;
  }

  if (str.includes("|") && (str.includes("+") || str.includes("-"))) {
    const blocks = segmentProblemContent(str);
    const hasTable = blocks.some((b) => b.type === "table");
    if (hasTable) {
      return (
        <div className="overflow-x-auto">
          {blocks.map((b, i) =>
            b.type === "table" ? (
              <SqlTableCard key={i} title={b.title} header={b.header} rows={b.rows} />
            ) : (
              <div key={i} className="font-mono text-xs text-zinc-200 whitespace-pre-wrap">
                {b.content}
              </div>
            )
          )}
        </div>
      );
    }
  }

  if ((str.startsWith("[") && str.endsWith("]")) || (str.startsWith("{") && str.endsWith("}"))) {
    try {
      const parsed = JSON.parse(str);
      if (Array.isArray(parsed) && parsed.length > 0 && typeof parsed[0] === "object" && parsed[0] !== null) {
        const keys = Object.keys(parsed[0]);
        const rows = parsed.map((item) => keys.map((k) => String(item[k] ?? "null")));
        return <SqlTableCard header={keys} rows={rows} />;
      }
      return (
        <pre className="whitespace-pre-wrap break-words font-mono text-xs text-zinc-200">
          {JSON.stringify(parsed, null, 2)}
        </pre>
      );
    } catch {
      // Fall through to plain text
    }
  }

  return (
    <pre className="whitespace-pre-wrap break-words font-mono text-xs leading-5 text-zinc-200">
      {str}
    </pre>
  );
}
