import type { ReactNode } from "react";
import { Check } from "lucide-react";
import { NON_ACADEMIC_CATEGORIES } from "@/constants/nonAcademicCatalog";

export function SelectableCard({
  selected,
  onClick,
  children,
  className = "",
}: {
  selected: boolean;
  onClick: () => void;
  children: ReactNode;
  className?: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`relative text-left transition-all duration-300 focus:outline-none focus-visible:ring-4 focus-visible:ring-[#243B8F]/25 ${className} ${
        selected
          ? "ring-2 ring-[#243B8F] shadow-lg shadow-[#243B8F]/15 scale-[1.01]"
          : "ring-1 ring-black/8 hover:ring-[#243B8F]/35 hover:shadow-md"
      }`}
    >
      {selected ? (
        <span className="absolute top-3 right-3 flex h-6 w-6 items-center justify-center rounded-full bg-[#DFFF2F] text-[#101A5C]">
          <Check className="h-3.5 w-3.5" strokeWidth={3} />
        </span>
      ) : null}
      {children}
    </button>
  );
}

export function NonAcademicCategoryGrid({
  selectedId,
  onSelect,
}: {
  selectedId: string | null;
  onSelect: (id: string) => void;
}) {
  return (
    <div className="grid grid-cols-2 gap-3 sm:gap-4">
      {NON_ACADEMIC_CATEGORIES.map((cat) => {
        const Icon = cat.icon;
        const selected = selectedId === cat.id;
        return (
          <SelectableCard
            key={cat.id}
            selected={selected}
            onClick={() => onSelect(cat.id)}
            className="rounded-2xl bg-white p-4 sm:p-5"
          >
            <div
              className={`mb-3 flex h-10 w-10 items-center justify-center rounded-xl ${
                selected ? "bg-[#DFFF2F]" : "bg-[#243B8F]/10"
              }`}
            >
              <Icon
                className={`h-5 w-5 ${
                  selected ? "text-[#101A5C]" : "text-[#243B8F]"
                }`}
              />
            </div>
            <p className="font-bold text-[#101A5C] leading-snug">{cat.label}</p>
            <p className="mt-0.5 text-xs text-[#626262]">{cat.hint}</p>
          </SelectableCard>
        );
      })}
    </div>
  );
}

export function SubcategoryPicker({
  categoryId,
  primarySkill,
  additionalSkills,
  otherSkillText,
  onPrimaryChange,
  onToggleAdditional,
  onOtherTextChange,
}: {
  categoryId: string;
  primarySkill: string | null;
  additionalSkills: string[];
  otherSkillText: string;
  onPrimaryChange: (id: string) => void;
  onToggleAdditional: (id: string) => void;
  onOtherTextChange: (text: string) => void;
}) {
  const category = NON_ACADEMIC_CATEGORIES.find((c) => c.id === categoryId);
  if (!category) return null;

  const showOther =
    primarySkill === "other" || additionalSkills.includes("other");

  return (
    <div className="space-y-6">
      <div>
        <h2 className="mb-3 text-sm font-bold uppercase tracking-wider text-[#243B8F]">
          Primary skill
        </h2>
        <div className="grid gap-2.5 sm:grid-cols-2">
          {category.subcategories.map((sub) => (
            <SelectableCard
              key={sub.id}
              selected={primarySkill === sub.id}
              onClick={() => onPrimaryChange(sub.id)}
              className="rounded-2xl bg-white px-4 py-3.5"
            >
              <span className="text-sm font-semibold text-[#101A5C]">
                {sub.label}
              </span>
            </SelectableCard>
          ))}
        </div>
      </div>

      {primarySkill ? (
        <div>
          <h2 className="mb-1 text-sm font-bold uppercase tracking-wider text-[#243B8F]">
            Also interested in{" "}
            <span className="font-normal normal-case tracking-normal text-[#626262]">
              (optional)
            </span>
          </h2>
          <p className="mb-3 text-xs text-[#626262]">
            Add related skills if you want a broader match.
          </p>
          <div className="flex flex-wrap gap-2">
            {category.subcategories
              .filter((s) => s.id !== primarySkill)
              .map((sub) => {
                const selected = additionalSkills.includes(sub.id);
                return (
                  <button
                    key={sub.id}
                    type="button"
                    onClick={() => onToggleAdditional(sub.id)}
                    className={`rounded-full px-3.5 py-1.5 text-sm font-semibold transition-colors ${
                      selected
                        ? "bg-[#243B8F] text-white"
                        : "bg-white text-[#101A5C] ring-1 ring-black/10 hover:ring-[#243B8F]/40"
                    }`}
                  >
                    {sub.label}
                  </button>
                );
              })}
          </div>
        </div>
      ) : null}

      {showOther ? (
        <div className="rounded-2xl bg-white p-4 ring-1 ring-black/8">
          <label
            htmlFor="other-skill"
            className="mb-1.5 block text-sm font-semibold text-[#101A5C]"
          >
            What are you looking to learn?
          </label>
          <input
            id="other-skill"
            value={otherSkillText}
            onChange={(e) => onOtherTextChange(e.target.value)}
            placeholder="Type a short description"
            className="w-full rounded-xl border border-black/10 bg-[#F6F7F2] px-3 py-2.5 text-sm text-[#101A5C] outline-none focus:ring-2 focus:ring-[#243B8F]/25"
            maxLength={120}
          />
        </div>
      ) : null}
    </div>
  );
}

export function GoalPicker({
  categoryId,
  selected,
  onChange,
  max = 3,
}: {
  categoryId: string;
  selected: string[];
  onChange: (ids: string[]) => void;
  max?: number;
}) {
  const goals =
    NON_ACADEMIC_CATEGORIES.find((c) => c.id === categoryId)?.goals ?? [];

  function toggle(id: string) {
    if (selected.includes(id)) {
      onChange(selected.filter((g) => g !== id));
      return;
    }
    if (selected.length >= max) return;
    onChange([...selected, id]);
  }

  return (
    <div className="space-y-3">
      <p className="text-sm text-[#626262]">
        Pick up to {max} — whatever feels most true right now.
      </p>
      <div className="grid gap-2.5">
        {goals.map((g) => {
          const isOn = selected.includes(g.id);
          const disabled = !isOn && selected.length >= max;
          return (
            <SelectableCard
              key={g.id}
              selected={isOn}
              onClick={() => {
                if (disabled) return;
                toggle(g.id);
              }}
              className={`rounded-2xl bg-white px-4 py-3.5 ${
                disabled ? "opacity-45" : ""
              }`}
            >
              <span className="text-sm font-semibold text-[#101A5C]">
                {g.label}
              </span>
            </SelectableCard>
          );
        })}
      </div>
    </div>
  );
}

export function LevelSelector({
  selected,
  onSelect,
}: {
  selected: string | null;
  onSelect: (id: string) => void;
}) {
  const levels = [
    { id: "complete-beginner", label: "Complete beginner", emoji: "🌱" },
    { id: "tried-a-little", label: "I've tried a little", emoji: "🙂" },
    { id: "comfortable-basics", label: "Comfortable with the basics", emoji: "💪" },
    { id: "level-up", label: "Looking to level up", emoji: "🔥" },
  ];

  return (
    <div className="grid gap-3">
      {levels.map((level) => (
        <SelectableCard
          key={level.id}
          selected={selected === level.id}
          onClick={() => onSelect(level.id)}
          className="flex items-center gap-4 rounded-2xl bg-white p-5"
        >
          <span className="text-2xl" aria-hidden>
            {level.emoji}
          </span>
          <span className="font-bold text-[#101A5C]">{level.label}</span>
        </SelectableCard>
      ))}
    </div>
  );
}

export function LearningPreferenceSelector({
  selected,
  onChange,
}: {
  selected: string[];
  onChange: (ids: string[]) => void;
}) {
  const prefs = [
    { id: "one-on-one", label: "1:1" },
    { id: "structured", label: "Structured sessions" },
    { id: "hands-on", label: "Hands-on / practical" },
    { id: "casual", label: "Casual / flexible" },
    { id: "project-based", label: "Project-based" },
    { id: "not-sure", label: "Not sure yet" },
  ];

  function toggle(id: string) {
    if (selected.includes(id)) {
      onChange(selected.filter((p) => p !== id));
    } else {
      onChange([...selected, id]);
    }
  }

  return (
    <div className="grid gap-2.5 sm:grid-cols-2">
      {prefs.map((p) => (
        <SelectableCard
          key={p.id}
          selected={selected.includes(p.id)}
          onClick={() => toggle(p.id)}
          className="rounded-2xl bg-white px-4 py-3.5"
        >
          <span className="text-sm font-semibold text-[#101A5C]">{p.label}</span>
        </SelectableCard>
      ))}
    </div>
  );
}
