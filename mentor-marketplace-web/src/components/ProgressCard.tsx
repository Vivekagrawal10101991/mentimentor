import { Link } from "react-router-dom";
import { ArrowRight, ChartNoAxesColumn } from "lucide-react";

/** Entry to the student's performance dashboard. */
export function ProgressCard() {
  return (
    <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
      <h2 className="mb-1 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
        <ChartNoAxesColumn className="h-5 w-5 text-[#243B8F]" aria-hidden />
        My performance
      </h2>
      <p className="text-sm text-slate-600">
        Quiz results, AI tutor use and feedback from your mentors. Your parents can have their own login.
      </p>
      <Link
        to="/progress"
        className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C]"
      >
        See my performance
        <ArrowRight className="h-4 w-4" aria-hidden />
      </Link>
    </section>
  );
}
