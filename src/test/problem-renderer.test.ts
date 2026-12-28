import { describe, expect, it } from "vitest";
import { sanitizeProblemText, segmentProblemContent } from "@/components/ProblemContentRenderer";

describe("ProblemContentRenderer sanitization", () => {
  it("decodes HTML entities, escaped whitespace, and removes stray dashes and code fences", () => {
    const raw =
      "Given n&#39;s value where 1 &le; n &le; 10&sup2;\\n```\\n---\\n• Keep it O(n)";
    const cleaned = sanitizeProblemText(raw);

    expect(cleaned).not.toContain("&#39;");
    expect(cleaned).not.toContain("&le;");
    expect(cleaned).not.toContain("&sup2;");
    expect(cleaned).not.toContain("\\n");
    expect(cleaned).not.toContain("```");
    expect(cleaned).not.toContain("---");
    expect(cleaned).toContain("n's");
    expect(cleaned).toContain("<=");
    expect(cleaned).toContain("10^2");
    expect(cleaned).toContain("• Keep it O(n)");
  });

  it("preserves ASCII SQL table structures when segmenting", () => {
    const sql = [
      "Table: Person",
      "+-------------+---------+",
      "| Column Name | Type    |",
      "+-------------+---------+",
      "| personId    | int     |",
      "+-------------+---------+",
    ].join("\n");

    const blocks = segmentProblemContent(sql);
    expect(blocks.some((b) => b.type === "table")).toBe(true);
    const table = blocks.find((b) => b.type === "table");
    expect(table && table.type === "table" ? table.header : []).toEqual(["Column Name", "Type"]);
  });
});
