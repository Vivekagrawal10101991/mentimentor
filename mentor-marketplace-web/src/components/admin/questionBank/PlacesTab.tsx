import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import type { Difficulty, Place, PlaceCount, QuestionFilter } from "@/features/questionBank/api";

const LEVELS = ["subject", "grade", "chapter", "topic", "subtopic"] as const;

type Node = {
  name: string;
  place: Partial<Place>;
  total: number;
  approved: number;
  by: Record<Difficulty, number>;
  children: Map<string, Node>;
};

function newNode(name: string, place: Partial<Place>): Node {
  return { name, place, total: 0, approved: 0, by: { EASY: 0, MEDIUM: 0, HARD: 0 }, children: new Map() };
}

function buildTree(rows: PlaceCount[]): Node {
  const root = newNode("", {});
  for (const row of rows) {
    if (row.status === "REJECTED") continue;
    let node = root;
    for (const level of LEVELS) {
      const name = row[level];
      let child = node.children.get(name);
      if (!child) {
        child = newNode(name, { ...node.place, [level]: name });
        node.children.set(name, child);
      }
      child.total += row.total;
      child.by[row.difficulty] += row.total;
      if (row.status === "APPROVED") child.approved += row.total;
      node = child;
    }
  }
  return root;
}

/** Everything in the bank except rejected questions, opened level by level. */
export function PlacesTab({
  places,
  onShowQuestions,
}: {
  places: PlaceCount[];
  onShowQuestions: (filter: QuestionFilter) => void;
}) {
  const root = buildTree(places);
  if (root.children.size === 0) {
    return (
      <div className="rounded-lg border border-[var(--admin-border)] bg-white">
        <AdminEmptyState title="No questions yet" description="They appear here once you add them from a PDF or Excel." />
      </div>
    );
  }
  return (
    <div className="space-y-1 rounded-lg border border-[var(--admin-border)] bg-white p-3">
      <p className="pb-2 text-xs text-zinc-500">
        Subject, then class, chapter, topic and subtopic. Open a row to see what is inside it.
      </p>
      <Branch node={root} onShowQuestions={onShowQuestions} />
    </div>
  );
}

function Branch({ node, onShowQuestions }: { node: Node; onShowQuestions: (filter: QuestionFilter) => void }) {
  const children = [...node.children.values()].sort((a, b) =>
    a.name.localeCompare(b.name, undefined, { numeric: true })
  );
  return (
    <ul className="space-y-1">
      {children.map((child) => {
        const row = (
          <span className="flex flex-1 flex-wrap items-center gap-x-3 gap-y-1 text-sm">
            <span className="font-medium text-zinc-900">{child.name || "Not named"}</span>
            <span className="text-xs text-zinc-500">
              {child.by.EASY} easy, {child.by.MEDIUM} medium, {child.by.HARD} hard. {child.approved} of{" "}
              {child.total} approved
            </span>
            <button
              type="button"
              className="text-xs font-medium text-zinc-700 underline underline-offset-2"
              onClick={(e) => {
                e.preventDefault();
                onShowQuestions(child.place);
              }}
            >
              View
            </button>
          </span>
        );
        const onlyBlank = child.children.size === 1 && child.children.has("");
        return (
          <li key={child.name}>
            {child.children.size === 0 || onlyBlank ? (
              <div className="flex px-2 py-1 pl-6">{row}</div>
            ) : (
              <details>
                <summary className="cursor-pointer rounded px-2 py-1 hover:bg-zinc-50 [&>span]:inline-flex">
                  {row}
                </summary>
                <div className="ml-3 border-l border-zinc-200 pl-2">
                  <Branch node={child} onShowQuestions={onShowQuestions} />
                </div>
              </details>
            )}
          </li>
        );
      })}
    </ul>
  );
}
