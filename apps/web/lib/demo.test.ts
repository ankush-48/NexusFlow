import { beforeEach, describe, expect, it, vi } from "vitest";
import { demoApi } from "./demo";
import type { Org, Snapshot } from "./model";

async function workspace() {
  const [org] = await demoApi<Org[]>("orgs");
  const base = "orgs/" + org.id;
  return { base, read: () => demoApi<Snapshot>(base + "/snapshot") };
}

describe("demo deletions", () => {
  beforeEach(() => {
    const store = new Map<string, string>();
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => store.get(key) ?? null,
      setItem: (key: string, value: string) => store.set(key, value),
    });
  });

  it("deletes a project together with its tasks", async () => {
    const { base, read } = await workspace();
    const before = await read();
    const target = before.projects[0];
    await demoApi(base + "/projects/" + target.id, "DELETE");
    const after = await read();
    expect(after.projects.map((item) => item.id)).not.toContain(target.id);
    expect(after.tasks.some((item) => item.projectId === target.id)).toBe(false);
    expect(after.tasks.length).toBeLessThan(before.tasks.length);
  });

  it("removes a member and unassigns their work", async () => {
    const { base, read } = await workspace();
    const member = (await read()).team.find((item) => item.role !== "Owner")!;
    await demoApi(base + "/members/" + member.id, "DELETE");
    const after = await read();
    expect(after.team.map((item) => item.id)).not.toContain(member.id);
    expect(after.tasks.some((item) => item.assignee === member.id)).toBe(false);
    expect(after.projects.some((item) => item.owner === member.id)).toBe(false);
  });

  it("refuses to remove the owner", async () => {
    const { base, read } = await workspace();
    const owner = (await read()).team.find((item) => item.role === "Owner")!;
    await expect(
      demoApi(base + "/members/" + owner.id, "DELETE"),
    ).rejects.toThrow("cannot be removed");
  });
});
