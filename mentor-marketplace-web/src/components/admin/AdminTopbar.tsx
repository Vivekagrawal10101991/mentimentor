import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Bell, LogOut, Menu, Search, X } from "lucide-react";
import { clearStoredSession } from "@/lib/sessionUser";
import { fetchAdminSearch } from "@/features/admin";

export function AdminTopbar({
  alertCount = 0,
  onMenuClick,
}: {
  alertCount?: number;
  onMenuClick?: () => void;
}) {
  const navigate = useNavigate();
  const [q, setQ] = useState("");
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [resultsOpen, setResultsOpen] = useState(false);
  const [hits, setHits] = useState<{
    mentors: { id: string; label: string }[];
    mentees: { id: string; label: string }[];
    bookings: { id: string; label: string }[];
  }>({ mentors: [], mentees: [], bookings: [] });

  async function onSearch(e: FormEvent) {
    e.preventDefault();
    const query = q.trim();
    if (query.length < 2) return;
    setSearching(true);
    setSearchError(null);
    setResultsOpen(true);
    const res = await fetchAdminSearch(query);
    setSearching(false);
    if (res.unavailable) {
      setSearchError("Search is not yet available.");
      setHits({ mentors: [], mentees: [], bookings: [] });
      return;
    }
    if (res.error) {
      setSearchError(res.error);
      return;
    }
    const data = res.data;
    setHits({
      mentors: (data?.mentors ?? []).slice(0, 5).map((m) => ({
        id: m.id,
        label: m.name || m.email || m.id,
      })),
      mentees: (data?.mentees ?? []).slice(0, 5).map((m) => ({
        id: m.id,
        label: m.name || m.email || m.id,
      })),
      bookings: (data?.bookings ?? []).slice(0, 5).map((b) => ({
        id: b.id,
        label: `${b.mentorName || "Mentor"} → ${b.menteeName || "Mentee"}`,
      })),
    });
  }

  function go(path: string) {
    setResultsOpen(false);
    navigate(path);
  }

  function signOut() {
    clearStoredSession();
    navigate("/admin/login", { replace: true });
  }

  const totalHits =
    hits.mentors.length + hits.mentees.length + hits.bookings.length;

  return (
    <header className="sticky top-0 z-30 flex h-14 items-center gap-3 border-b border-[var(--admin-border)] bg-[var(--admin-surface)] px-4">
      <button
        type="button"
        className="rounded-md p-2 text-zinc-600 hover:bg-zinc-100 lg:hidden"
        onClick={onMenuClick}
        aria-label="Open menu"
      >
        <Menu className="h-5 w-5" />
      </button>

      <form onSubmit={onSearch} className="relative max-w-xl flex-1">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-zinc-400" />
        <input
          type="search"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder="Search mentors, mentees, bookings…"
          className="h-9 w-full rounded-md border border-zinc-200 bg-zinc-50 pl-9 pr-3 text-sm text-zinc-900 placeholder:text-zinc-400 focus:border-zinc-400 focus:bg-white focus:outline-none focus:ring-2 focus:ring-zinc-300/50"
        />
        {resultsOpen && (
          <div className="absolute left-0 right-0 top-full z-40 mt-1 max-h-80 overflow-y-auto rounded-md border border-zinc-200 bg-white shadow-lg">
            <div className="flex items-center justify-between border-b border-zinc-100 px-3 py-2">
              <p className="text-xs font-medium text-zinc-500">
                {searching ? "Searching…" : "Results"}
              </p>
              <button
                type="button"
                onClick={() => setResultsOpen(false)}
                className="rounded p-0.5 text-zinc-400 hover:bg-zinc-100"
                aria-label="Close"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
            {searchError && (
              <p className="px-3 py-3 text-sm text-amber-800">{searchError}</p>
            )}
            {!searching && !searchError && totalHits === 0 && (
              <p className="px-3 py-3 text-sm text-zinc-500">No matches.</p>
            )}
            {hits.mentors.length > 0 && (
              <ResultGroup
                title="Mentors"
                items={hits.mentors}
                onPick={(id) => go(`/admin/mentors/${id}`)}
              />
            )}
            {hits.mentees.length > 0 && (
              <ResultGroup
                title="Mentees"
                items={hits.mentees}
                onPick={(id) => go(`/admin/mentees/${id}`)}
              />
            )}
            {hits.bookings.length > 0 && (
              <ResultGroup
                title="Bookings"
                items={hits.bookings}
                onPick={(id) => go(`/admin/bookings/${id}`)}
              />
            )}
          </div>
        )}
      </form>

      <button
        type="button"
        onClick={() => navigate("/admin/overview")}
        className="relative rounded-md p-2 text-zinc-600 hover:bg-zinc-100"
        aria-label="Alerts"
        title="Alerts"
      >
        <Bell className="h-5 w-5" />
        {alertCount > 0 && (
          <span className="absolute right-1 top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-600 px-1 text-[10px] font-semibold text-white">
            {alertCount > 99 ? "99+" : alertCount}
          </span>
        )}
      </button>

      <button
        type="button"
        onClick={signOut}
        className="inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
      >
        <LogOut className="h-4 w-4" />
        <span className="hidden sm:inline">Sign out</span>
      </button>
    </header>
  );
}

function ResultGroup({
  title,
  items,
  onPick,
}: {
  title: string;
  items: { id: string; label: string }[];
  onPick: (id: string) => void;
}) {
  return (
    <div className="border-b border-zinc-50 py-1 last:border-0">
      <p className="px-3 py-1 text-[10px] font-semibold uppercase tracking-wide text-zinc-400">
        {title}
      </p>
      <ul>
        {items.map((item) => (
          <li key={item.id}>
            <button
              type="button"
              onClick={() => onPick(item.id)}
              className="w-full px-3 py-1.5 text-left text-sm text-zinc-800 hover:bg-zinc-50"
            >
              {item.label}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
