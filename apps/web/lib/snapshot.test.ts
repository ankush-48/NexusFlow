import { describe, expect, it } from "vitest";
import type { Task } from "./model";
import { loadSnapshot } from "./snapshot";

const task = (id: string) => ({ id }) as Task;

describe("snapshot loading", () => {
  it("follows the task cursor and drops repeats", async () => {
    const paths: string[] = [];
    const replies: Record<string, unknown> = {
      "orgs/a/snapshot": { tasks: [task("1"), task("2")], tasksCursor: "5_x" },
      "orgs/a/tasks?cursor=5_x": { tasks: [task("2"), task("3")], nextCursor: "4_y" },
      "orgs/a/tasks?cursor=4_y": { tasks: [task("4")], nextCursor: null },
    };
    const result = await loadSnapshot(async <T,>(path: string) => {
      paths.push(path);
      return replies[path] as T;
    }, "orgs/a");
    expect(result.tasks.map((item) => item.id)).toEqual(["1", "2", "3", "4"]);
    expect(paths).toHaveLength(3);
  });
});
