import { useEffect, useMemo, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { motion } from "motion/react";
import { Logo } from "@/components/Logo";
import { LearningPackagePicker } from "@/components/learning/LearningPackagePicker";
import { normalizeApiError } from "@/lib/apiError";
import { formatInrRupees } from "@/lib/money";
import { navigateBack } from "@/lib/navigateBack";
import { apiBaseUrl } from "@/config/env";
import { endpoints, httpClient } from "@/services/api";
import type { PublicLearningPackage } from "@/types";
import { ArrowLeft, FileText, Loader2, X } from "lucide-react";

type ShowcaseWorkItem = {
  id: string;
  contentPath: string;
  caption?: string | null;
  originalFilename?: string | null;
};

type ShowcaseData = {
  mentorId: string;
  fullName: string;
  headline?: string | null;
  bio?: string | null;
  experienceDetails?: string | null;
  expertiseCategories?: string[];
  expertiseSubcategories?: string[];
  hasIntroVideo: boolean;
  introVideoPath?: string | null;
  workItems?: ShowcaseWorkItem[];
  hasResume: boolean;
  resumeFilename?: string | null;
  resumePath?: string | null;
  teachingMode?: string | null;
  city?: string | null;
  learningPackages?: PublicLearningPackage[];
};

function mediaUrl(path: string | null | undefined): string | null {
  if (!path) return null;
  const base = apiBaseUrl?.replace(/\/$/, "") ?? "";
  return `${base}${path.startsWith("/") ? path : `/${path}`}`;
}

export function MentorShowcasePage() {
  const { mentorId } = useParams<{ mentorId: string }>();
  const navigate = useNavigate();
  const location = useLocation();
  const [data, setData] = useState<ShowcaseData | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [lightbox, setLightbox] = useState<string | null>(null);
  const [workUrls, setWorkUrls] = useState<Record<string, string>>({});
  const [packages, setPackages] = useState<PublicLearningPackage[]>([]);

  function goBack() {
    navigateBack(navigate, { fallback: "/", locationKey: location.key });
  }

  useEffect(() => {
    if (!mentorId) return;
    let cancelled = false;
    const blobUrls: string[] = [];
    (async () => {
      setLoading(true);
      setError(null);
      try {
        const { data: showcase } = await httpClient.get<ShowcaseData>(
          endpoints.mentorShowcase(mentorId)
        );
        if (cancelled) return;
        setData(showcase);
        const embedded = showcase.learningPackages ?? [];
        if (embedded.length > 0) {
          setPackages(embedded);
        } else {
          try {
            const { data: pkgRes } = await httpClient.get<{ data: PublicLearningPackage[] }>(
              endpoints.mentorLearningPackages(mentorId)
            );
            if (!cancelled) setPackages(pkgRes.data ?? []);
          } catch {
            if (!cancelled) setPackages([]);
          }
        }

        const urls: Record<string, string> = {};
        for (const item of showcase.workItems ?? []) {
          try {
            const { data: blob } = await httpClient.get<Blob>(item.contentPath, {
              responseType: "blob",
              timeout: 60_000,
            });
            const url = URL.createObjectURL(blob);
            blobUrls.push(url);
            urls[item.id] = url;
          } catch {
            const fallback = mediaUrl(item.contentPath);
            if (fallback) urls[item.id] = fallback;
          }
        }
        if (!cancelled) setWorkUrls(urls);
      } catch (err) {
        if (!cancelled) {
          setError(normalizeApiError(err) || "This mentor showcase is not available.");
          setData(null);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
      for (const url of blobUrls) URL.revokeObjectURL(url);
    };
  }, [mentorId]);

  const skills = useMemo(() => {
    if (!data) return [];
    if (data.expertiseSubcategories?.length) return data.expertiseSubcategories;
    return data.expertiseCategories ?? [];
  }, [data]);

  const introSrc = mediaUrl(data?.introVideoPath);

  if (loading) {
    return (
      <div className="min-h-screen bg-[#F7F5F1] flex items-center justify-center text-sm text-slate-600 gap-2">
        <Loader2 className="w-4 h-4 animate-spin" />
        Loading showcase…
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="min-h-screen bg-[#F7F5F1] px-4 py-10">
        <div className="mx-auto max-w-lg rounded-2xl border border-rose-200 bg-white p-6 text-center">
          <p className="text-sm text-rose-800 mb-4">{error || "Showcase unavailable."}</p>
          <button
            type="button"
            onClick={goBack}
            className="inline-flex h-10 items-center justify-center rounded-xl border-2 border-gray-300 bg-white px-4 text-sm font-medium text-gray-900 hover:bg-gray-50"
          >
            Go back
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F7F5F1]">
      <header className="sticky top-0 z-20 border-b border-stone-200/80 bg-[#F7F5F1]/90 backdrop-blur-md">
        <div className="mx-auto flex max-w-3xl items-center gap-3 px-4 py-3">
          <button
            type="button"
            onClick={goBack}
            className="flex h-9 w-9 items-center justify-center rounded-full hover:bg-stone-200/60"
            aria-label="Back"
          >
            <ArrowLeft className="h-4 w-4" />
          </button>
          <Logo className="h-11 w-auto" />
          <span className="ml-auto text-xs font-medium text-stone-500">Intro & work</span>
        </div>
      </header>

      <main className="mx-auto max-w-3xl px-4 py-8 space-y-10 pb-28">
        <motion.section
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.35 }}
        >
          <p className="mb-2 text-xs font-semibold uppercase tracking-[0.14em] text-stone-500">
            Mentor showcase
          </p>
          <h1
            className="text-3xl sm:text-4xl font-bold text-stone-900 mb-2"
            style={{ fontFamily: "var(--font-display)" }}
          >
            {data.fullName}
          </h1>
          <p className="text-stone-600">
            {skills.slice(0, 4).join(" · ") || data.headline || "Skill mentor"}
            {data.city ? ` · ${data.city}` : ""}
          </p>
        </motion.section>

        {data.hasIntroVideo && introSrc ? (
          <motion.section
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.4, delay: 0.05 }}
            className="overflow-hidden rounded-2xl bg-stone-900 shadow-lg shadow-stone-900/10"
          >
            <video
              controls
              playsInline
              preload="metadata"
              className="aspect-video w-full bg-black"
              src={introSrc}
            >
              Your browser does not support video playback.
            </video>
          </motion.section>
        ) : null}

        {(data.bio || data.experienceDetails) && (
          <motion.section
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.35, delay: 0.1 }}
            className="space-y-2"
          >
            <h2
              className="text-lg font-semibold text-stone-900"
              style={{ fontFamily: "var(--font-display)" }}
            >
              About me
            </h2>
            <p className="text-sm leading-relaxed text-stone-700 whitespace-pre-wrap">
              {data.bio && !data.bio.includes("being built")
                ? data.bio
                : data.experienceDetails || "This mentor has not added a bio yet."}
            </p>
          </motion.section>
        )}

        {skills.length > 0 ? (
          <section className="space-y-3">
            <h2
              className="text-lg font-semibold text-stone-900"
              style={{ fontFamily: "var(--font-display)" }}
            >
              What I can help you with
            </h2>
            <div className="flex flex-wrap gap-2">
              {skills.map((skill) => (
                <span
                  key={skill}
                  className="rounded-full bg-stone-200/70 px-3 py-1.5 text-sm font-medium text-stone-800"
                >
                  {skill}
                </span>
              ))}
            </div>
          </section>
        ) : null}

        <section className="space-y-4">
          <h2
            className="text-lg font-semibold text-stone-900"
            style={{ fontFamily: "var(--font-display)" }}
          >
            My work
          </h2>
          {(data.workItems?.length ?? 0) === 0 ? (
            <p className="text-sm text-stone-500">No work samples shared yet.</p>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
              {(data.workItems ?? []).map((item, idx) => (
                <motion.button
                  key={item.id}
                  type="button"
                  initial={{ opacity: 0, scale: 0.96 }}
                  animate={{ opacity: 1, scale: 1 }}
                  transition={{ delay: 0.04 * idx }}
                  onClick={() => setLightbox(workUrls[item.id] ?? null)}
                  className="aspect-square overflow-hidden rounded-xl bg-stone-200 focus:outline-none focus-visible:ring-2 focus-visible:ring-stone-800"
                >
                  {workUrls[item.id] ? (
                    <img
                      src={workUrls[item.id]}
                      alt={item.caption || item.originalFilename || "Work sample"}
                      className="h-full w-full object-cover transition duration-300 hover:scale-105"
                      loading="lazy"
                    />
                  ) : (
                    <div className="flex h-full items-center justify-center text-xs text-stone-500">
                      …
                    </div>
                  )}
                </motion.button>
              ))}
            </div>
          )}
        </section>

        {data.experienceDetails && data.bio && !data.bio.includes(data.experienceDetails) ? (
          <section className="space-y-2">
            <h2
              className="text-lg font-semibold text-stone-900"
              style={{ fontFamily: "var(--font-display)" }}
            >
              My experience
            </h2>
            <p className="text-sm leading-relaxed text-stone-700 whitespace-pre-wrap">
              {data.experienceDetails}
            </p>
          </section>
        ) : null}

        {data.hasResume && data.resumePath ? (
          <section className="space-y-3">
            <h2
              className="text-lg font-semibold text-stone-900"
              style={{ fontFamily: "var(--font-display)" }}
            >
              Resume
            </h2>
            <a
              href={mediaUrl(data.resumePath) ?? "#"}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-2 rounded-xl border border-stone-300 bg-white px-4 py-3 text-sm font-medium text-stone-800 hover:bg-stone-50"
            >
              <FileText className="h-4 w-4" />
              View {data.resumeFilename || "resume"}
            </a>
          </section>
        ) : null}

        {packages.length > 0 ? (
          <motion.section
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className="rounded-2xl border border-stone-200 bg-white px-5 py-6 space-y-4"
          >
            <LearningPackagePicker
              title="Learn with me"
              subtitle="Choose how deeply you want to learn."
              packages={packages}
              onSelect={(pkg) =>
                navigate(`/mentors/${data.mentorId}/book?packageType=${pkg.packageType}`)
              }
            />
            <p className="text-center text-xs text-stone-500">
              From {formatInrRupees(Math.min(...packages.map((p) => p.learnerPaidAmount)))}
            </p>
          </motion.section>
        ) : null}

        <section className="rounded-2xl border border-stone-200 bg-white px-5 py-6 text-center space-y-3">
          <p className="text-sm text-stone-600">Ready to learn from me?</p>
          <Link
            to={`/mentors/${data.mentorId}/book`}
            className="inline-flex h-11 w-full sm:w-auto items-center justify-center rounded-xl bg-stone-900 px-6 text-sm font-medium text-white hover:bg-stone-800"
          >
            Book a session
          </Link>
        </section>
      </main>

      {lightbox ? (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4"
          onClick={() => setLightbox(null)}
          role="presentation"
        >
          <button
            type="button"
            className="absolute right-4 top-4 rounded-full bg-white/10 p-2 text-white"
            onClick={() => setLightbox(null)}
            aria-label="Close"
          >
            <X className="h-5 w-5" />
          </button>
          <img
            src={lightbox}
            alt="Work sample enlarge"
            className="max-h-[90vh] max-w-full rounded-lg object-contain"
            onClick={(e) => e.stopPropagation()}
          />
        </div>
      ) : null}
    </div>
  );
}
