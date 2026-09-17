import { MouseEvent, ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { getStoredAccessToken } from "@/lib/sessionUser";

type FindMentorLinkProps = {
  children: ReactNode;
  className?: string;
  /** When signed in, go to search (or custom). Guests always go to the find-mentor quiz. */
  signedInTo?: string;
  onClick?: (event: MouseEvent<HTMLAnchorElement>) => void;
};

/**
 * "Find mentor" CTA: guests enter the preference quiz; signed-in users go to search.
 */
export function FindMentorLink({
  children,
  className,
  signedInTo = "/search",
  onClick,
}: FindMentorLinkProps) {
  const navigate = useNavigate();
  const signedIn = !!getStoredAccessToken();
  const to = signedIn ? signedInTo : "/find-mentor";

  function handleClick(event: MouseEvent<HTMLAnchorElement>) {
    onClick?.(event);
    if (event.defaultPrevented) {
      return;
    }
    event.preventDefault();
    navigate(to);
  }

  return (
    <Link to={to} className={className} onClick={handleClick}>
      {children}
    </Link>
  );
}
