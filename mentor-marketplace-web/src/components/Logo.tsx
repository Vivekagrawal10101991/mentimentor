interface LogoProps {
  className?: string;
  /** "default" = official wordmark. "white" = light treatment for dark backgrounds. */
  variant?: "default" | "white";
}

/**
 * Official mentimentor wordmark (transparent — no white plate):
 * navy pin + "ment", separate dotted "i", "mentor" in a lime pill.
 */
export function Logo({ className = "h-12 w-auto", variant = "default" }: LogoProps) {
  const navy = variant === "white" ? "#FFFFFF" : "#101A5C";
  const lime = "#DFFF2F";
  const mentorText = "#101A5C";

  return (
    <svg
      viewBox="0 0 860 240"
      className={className}
      xmlns="http://www.w3.org/2000/svg"
      aria-label="mentimentor"
      role="img"
      fill="none"
      style={{ objectFit: "contain" }}
    >
      {/* pin + curve under "ment" */}
      <path
        d="M60,80 L60,165 Q60,180 80,180 Q195,171 308,179"
        stroke={navy}
        strokeWidth="11"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="60" cy="55" r="25" fill={navy} />

      <text
        x="110"
        y="158"
        fontFamily="'Baloo 2', Manrope, sans-serif"
        fontWeight="700"
        fontSize="92"
        fill={navy}
      >
        ment
      </text>

      {/* i stem + lime dot */}
      <path
        d="M344,120 L344,180"
        stroke={navy}
        strokeWidth="11"
        strokeLinecap="round"
      />
      <circle
        cx="344"
        cy="104"
        r="12"
        fill={lime}
        stroke={navy}
        strokeWidth="4"
      />

      <rect x="371" y="82" width="333" height="98" rx="18" fill={lime} />
      <text
        x="385"
        y="158"
        fontFamily="'Baloo 2', Manrope, sans-serif"
        fontWeight="700"
        fontSize="92"
        fill={mentorText}
      >
        mentor
      </text>
    </svg>
  );
}
