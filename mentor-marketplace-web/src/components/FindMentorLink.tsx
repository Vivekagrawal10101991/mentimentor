import { MouseEvent, ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { clearFindMentorPrefs, clearRematchRequestId } from "@/lib/findMentorPrefs";

type FindMentorLinkProps = {
  children: ReactNode;
  className?: string;
  /** Override destination (default: preference quiz). */
  to?: string;
  onClick?: (event: MouseEvent<HTMLAnchorElement>) => void;
};

/**
 * "Find mentor" CTA: opens the find-mentor preference quiz for everyone
 * (guests and signed-in users). Clears any in-progress quiz so each click starts fresh.
 */
export function FindMentorLink({
  children,
  className,
  to = "/find-mentor",
  onClick,
}: FindMentorLinkProps) {
  const navigate = useNavigate();

  function handleClick(event: MouseEvent<HTMLAnchorElement>) {
    onClick?.(event);
    if (event.defaultPrevented) {
      return;
    }
    event.preventDefault();
    if (to.startsWith("/find-mentor")) {
      clearFindMentorPrefs();
      clearRematchRequestId();
    }
    navigate(to);
  }

  return (
    <Link to={to} className={className} onClick={handleClick}>
      {children}
    </Link>
  );
}
