import { useNavigate } from "react-router-dom";
import { Calendar, Home as HomeIcon, User } from "lucide-react";

export type AppBottomTab = "home" | "sessions" | "profile";

type AppBottomNavProps = {
  active?: AppBottomTab | null;
  onHome?: () => void;
  onSessions?: () => void;
  onProfile?: () => void;
};

export function AppBottomNav({
  active,
  onHome,
  onSessions,
  onProfile,
}: AppBottomNavProps) {
  const navigate = useNavigate();

  function tabClass(tab: AppBottomTab) {
    return `flex flex-col items-center gap-1 rounded-xl px-4 py-2 transition-colors ${
      active === tab
        ? "bg-[#243B8F]/10 text-[#243B8F]"
        : "text-slate-500 hover:bg-slate-50 hover:text-[#101A5C]"
    }`;
  }

  return (
    <nav className="fixed bottom-0 left-0 right-0 z-40 border-t border-[#243B8F]/12 bg-white/95 px-2 py-2 backdrop-blur-sm">
      <div className="mx-auto flex max-w-lg items-center justify-around">
        <button
          type="button"
          onClick={() => (onHome ? onHome() : navigate("/"))}
          className={tabClass("home")}
        >
          <HomeIcon className="h-6 w-6" strokeWidth={active === "home" ? 2.25 : 1.75} />
          <span className="text-xs font-semibold">Home</span>
        </button>
        <button
          type="button"
          onClick={() => (onSessions ? onSessions() : navigate("/dashboard?tab=sessions"))}
          className={tabClass("sessions")}
        >
          <Calendar
            className="h-6 w-6"
            strokeWidth={active === "sessions" ? 2.25 : 1.75}
          />
          <span className="text-xs font-semibold">Sessions</span>
        </button>
        <button
          type="button"
          onClick={() => (onProfile ? onProfile() : navigate("/profiles"))}
          className={tabClass("profile")}
        >
          <User className="h-6 w-6" strokeWidth={active === "profile" ? 2.25 : 1.75} />
          <span className="text-xs font-semibold">Profile</span>
        </button>
      </div>
    </nav>
  );
}
