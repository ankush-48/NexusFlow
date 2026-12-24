import type { Snapshot, Task } from "./model";

type Get = <T>(path: string) => Promise<T>;
type TaskPage = { tasks: Task[]; nextCursor: string | null };

// The snapshot carries the first page of tasks. Follow the cursor for the rest.
export async function loadSnapshot(get: Get, base: string): Promise<Snapshot> {
  const snapshot = await get<Snapshot>(base + "/snapshot");
  if (!snapshot.tasksCursor) return snapshot;
  const tasks = new Map(snapshot.tasks.map((task) => [task.id, task]));
  let cursor: string | null = snapshot.tasksCursor;
  while (cursor) {
    const page: TaskPage = await get<TaskPage>(
      base + "/tasks?cursor=" + encodeURIComponent(cursor),
    );
    for (const task of page.tasks)
      if (!tasks.has(task.id)) tasks.set(task.id, task);
    cursor = page.nextCursor;
  }
  return { ...snapshot, tasks: [...tasks.values()], tasksCursor: null };
}
