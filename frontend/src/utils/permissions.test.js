import { describe, expect, it } from "vitest";
import { canModerate, canParticipate, participationLock } from "./permissions";

const ana = { username: "ana", role: "USER", faculty: { code: "ACS" }, moderatorOf: [] };
const mihai = { username: "mihai", role: "USER", faculty: { code: "ETTI" }, moderatorOf: [] };
const moderator = { ...mihai, moderatorOf: ["ACS"] };
const admin = { username: "admin", role: "ADMIN", faculty: null, moderatorOf: [] };

// Same cases as PermissionServiceTest on the server, so the buttons match what the API allows.
describe("permissions", () => {
  it("lets only students of the community's faculty take part, everyone in an open community", () => {
    expect(canParticipate(ana, "ACS")).toBe(true);
    expect(canParticipate(mihai, "ACS")).toBe(false);
    expect(canParticipate(null, "ACS")).toBe(false);
    expect(canParticipate(mihai, null)).toBe(true);
    expect(participationLock(mihai, "ACS")).toMatch(/Only ACS students/);
    expect(participationLock(null, "ACS")).toBeNull();
  });

  it("lets moderators of the faculty and the admin moderate and take part", () => {
    expect(canModerate(moderator, "ACS")).toBe(true);
    expect(canParticipate(moderator, "ACS")).toBe(true);
    expect(canModerate(ana, "ACS")).toBe(false);
    expect(canModerate(admin, "ACS")).toBe(true);
    expect(canModerate(admin, null)).toBe(true);
    expect(canModerate(moderator, null)).toBe(false);
  });

  it("lets a suspended account only read, until the suspension ends", () => {
    const tomorrow = new Date(Date.now() + 86_400_000).toISOString();
    expect(canParticipate({ ...ana, suspendedUntil: tomorrow }, "ACS")).toBe(false);
    expect(canModerate({ ...moderator, suspendedUntil: "9999-12-31T00:00:00Z" }, "ACS")).toBe(false);
    expect(participationLock({ ...ana, suspendedUntil: tomorrow }, "ACS")).toMatch(/^Your account is suspended until .+\. You can still read\.$/);
    expect(participationLock({ ...mihai, suspendedUntil: "9999-12-31T00:00:00Z" }, "ACS")).toBe(
      "Your account is suspended permanently. You can still read.",
    );
    expect(canParticipate({ ...ana, suspendedUntil: "2020-01-01T00:00:00Z" }, "ACS")).toBe(true);
  });
});
