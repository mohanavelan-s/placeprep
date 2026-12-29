import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import PlacePrepRobotInterviewer from "@/components/PlacePrepRobotInterviewer";

describe("PlacePrepRobotInterviewer", () => {
  it("renders PlacePrep P crest emblem and live state label", () => {
    render(<PlacePrepRobotInterviewer state="talking" gazeOffsetX={0.3} />);
    expect(screen.getByText("P")).toBeInTheDocument();
    expect(screen.getByText("Speaking prompt")).toBeInTheDocument();
    expect(
      screen.getByRole("img", { name: /PlacePrep AI Interviewer Robot/i })
    ).toBeInTheDocument();
  });

  it("updates label cleanly for nodding and encouraging reactions", () => {
    const { rerender } = render(<PlacePrepRobotInterviewer state="nodding" />);
    expect(screen.getByText("Acknowledging")).toBeInTheDocument();

    rerender(<PlacePrepRobotInterviewer state="encouraging" />);
    expect(screen.getByText("Strong signal")).toBeInTheDocument();
  });
});
