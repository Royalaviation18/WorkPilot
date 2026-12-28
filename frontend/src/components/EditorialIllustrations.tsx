/**
 * Hand-drawn editorial ink-line SVG illustrations matching WorkPilot's warm paper aesthetic.
 */
export function HeroTeamIllustration() {
  return (
    <svg
      viewBox="0 0 420 260"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className="editorial-svg hero-svg"
      role="img"
      aria-label="Illustration of a team collaborating with cloud, database, folder, and workflow tools"
    >
      {/* Back-left character (Database) */}
      <g className="svg-bob-slow" stroke="#1F241D" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="136" cy="52" r="24" fill="#FFFFFF" />
        <path d="M126 30c2-8 7-10 9-2 3-8 8-8 9 1 3-6 7-5 6 3" />
        <circle cx="129" cy="52" r="1.8" fill="#1F241D" />
        <circle cx="143" cy="52" r="1.8" fill="#1F241D" />
        <path d="M132 60c3 3 6 3 9 0" />
        <path d="M104 102c4-18 16-26 32-26s28 8 32 26l4 42h-72l4-42z" fill="#FFFFFF" />
        {/* Database cylinder icon */}
        <ellipse cx="136" cy="100" rx="11" ry="4" fill="#F2F0E8" />
        <path d="M125 100v18c0 2.5 5 4 11 4s11-1.5 11-4v-18" fill="#F2F0E8" />
        <path d="M125 109c0 2.2 5 3.8 11 3.8s11-1.6 11-3.8" />
      </g>

      {/* Back-right character (Workspace screen) */}
      <g className="svg-bob-alt" stroke="#1F241D" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="282" cy="56" r="23" fill="#FFFFFF" />
        <path d="M270 35c4-9 10-10 12-1 4-8 10-7 10 2 5-5 8-2 6 5" />
        <path d="M303 44c9 2 14 10 10 20-4 8-3 15 3 20" />
        <circle cx="275" cy="56" r="1.8" fill="#1F241D" />
        <circle cx="289" cy="56" r="1.8" fill="#1F241D" />
        <path d="M278 64c3 3 6 3 9 0" />
        <path d="M250 104c4-17 16-24 32-24s28 7 32 24l4 40h-72l4-40z" fill="#FFFFFF" />
        {/* Monitor icon */}
        <rect x="270" y="96" width="24" height="17" rx="2" fill="#F2F0E8" />
        <path d="M278 113v6M286 113v6M274 119h16" />
      </g>

      {/* Front-left character (Cloud storage) */}
      <g className="svg-bob" stroke="#1F241D" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="88" cy="116" r="24" fill="#FFFFFF" />
        <path d="M77 95c2-7 7-9 9-1 3-8 8-7 9 1 3-6 7-4 6 3" />
        <path d="M64 114c-8 2-11 8-9 15M112 114c8 2 11 8 9 15" />
        <circle cx="81" cy="116" r="1.8" fill="#1F241D" />
        <circle cx="95" cy="116" r="1.8" fill="#1F241D" />
        <path d="M84 124c3 3 6 3 9 0" />
        <path d="M56 164c4-16 15-24 32-24s28 8 32 24l4 46H52l4-46z" fill="#FFFFFF" />
        <path d="M68 210v32h14v-32M94 210v32h14v-32" fill="#FFFFFF" />
        {/* Cloud icon */}
        <path d="M76 178c-5 0-8-3.5-8-7.5 0-3.8 2.8-6.8 6.4-7.3 1.3-4.6 5.5-7.7 10.6-7.7 6 0 11 4.8 11 10.8 0 .4 0 .8-.1 1.2 3.2.8 5.1 3.4 5.1 6.3 0 3.7-3 5.2-6.8 5.2H76z" fill="#F2F0E8" />
      </g>

      {/* Front-center character (Documents folder) */}
      <g className="svg-bob-slow" stroke="#1F241D" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="206" cy="112" r="26" fill="#FFFFFF" />
        <path d="M196 89c2-8 7-10 9-2 3-8 8-7 9 2 3-6 7-4 6 3" />
        <circle cx="198" cy="112" r="2" fill="#1F241D" />
        <circle cx="214" cy="112" r="2" fill="#1F241D" />
        <path d="M201 121c3.5 3 7 3 10.5 0" />
        <path d="M168 164c5-18 19-26 38-26s33 8 38 26l5 48h-86l5-48z" fill="#FFFFFF" />
        <path d="M182 212v30h16v-30M214 212v30h16v-30" fill="#FFFFFF" />
        {/* Folder icon */}
        <path d="M190 162h10l3 4h19v20h-32v-24z" fill="#F2F0E8" />
      </g>

      {/* Front-right character (Global workflows / glasses) */}
      <g className="svg-bob-alt" stroke="#1F241D" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="328" cy="116" r="24" fill="#FFFFFF" />
        <path d="M316 95c4-8 10-8 12-1 4-8 10-6 11 2" />
        <rect x="312" y="109" width="13" height="10" rx="3" fill="#FFFFFF" />
        <rect x="331" y="109" width="13" height="10" rx="3" fill="#FFFFFF" />
        <path d="M325 114h6" />
        <circle cx="318.5" cy="114" r="1.5" fill="#1F241D" />
        <circle cx="337.5" cy="114" r="1.5" fill="#1F241D" />
        <path d="M323 125c3 2.5 7 2.5 10 0" />
        <path d="M294 164c4-16 17-24 34-24s30 8 34 24l4 46h-76l4-46z" fill="#FFFFFF" />
        <path d="M308 210v32h14v-32M334 210v32h14v-32" fill="#FFFFFF" />
        {/* Globe icon */}
        <circle cx="328" cy="175" r="13" fill="#F2F0E8" />
        <ellipse cx="328" cy="175" rx="6" ry="13" />
        <path d="M315 175h26" />
      </g>

      {/* Linked hands across front row */}
      <g stroke="#1F241D" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
        <path d="M120 166c16 8 32 8 48 0" />
        <path d="M244 166c16 8 34 8 50 0" />
      </g>
    </svg>
  );
}

export function IdeaCycleIllustration() {
  return (
    <svg
      viewBox="0 0 210 190"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className="editorial-svg story-svg"
      role="img"
      aria-label="Illustration of team members sharing ideas, notes, and workflows in a loop"
    >
      {/* Orbiting dashed ring / arrows */}
      <g className="svg-orbit" stroke="#1F241D" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M62 66c-12 22-8 50 10 66" />
        <path d="M65 133l7-1-2-7" />
        <path d="M148 52c16 18 18 48 4 70" />
        <path d="M150 123l2-7 6 3" />
      </g>

      {/* Top character */}
      <g stroke="#1F241D" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="105" cy="40" r="21" fill="#FFFFFF" />
        <path d="M94 21c3-8 8-8 10-1 3-8 8-7 9 1 3-5 7-4 6 3" />
        <circle cx="99" cy="40" r="1.6" fill="#1F241D" />
        <circle cx="111" cy="40" r="1.6" fill="#1F241D" />
        <path d="M101 47c2.5 2.5 5.5 2.5 8 0" />
      </g>

      {/* Right character */}
      <g stroke="#1F241D" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="164" cy="108" r="20" fill="#FFFFFF" />
        <path d="M154 90c3-7 8-7 10-1 3-7 8-6 9 1" />
        <circle cx="158" cy="108" r="1.6" fill="#1F241D" />
        <circle cx="170" cy="108" r="1.6" fill="#1F241D" />
        <path d="M160 115c2.5 2.5 5.5 2.5 8 0" />
      </g>

      {/* Left character (glasses) */}
      <g stroke="#1F241D" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="48" cy="112" r="20" fill="#FFFFFF" />
        <path d="M38 94c3-7 9-7 10-1 4-7 9-5 10 2" />
        <rect x="35" y="106" width="11" height="8" rx="2.5" fill="#FFFFFF" />
        <rect x="50" y="106" width="11" height="8" rx="2.5" fill="#FFFFFF" />
        <path d="M46 110h4" />
        <circle cx="40.5" cy="110" r="1.3" fill="#1F241D" />
        <circle cx="55.5" cy="110" r="1.3" fill="#1F241D" />
        <path d="M44 120c2.5 2 5.5 2 8 0" />
      </g>

      {/* Paper plane & document envelope */}
      <g className="svg-bob" stroke="#1F241D" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M62 56l20-7-9 17-3-6-8-4z" fill="#FFFFFF" />
        <rect x="92" y="138" width="26" height="19" rx="2" fill="#FFFFFF" />
        <path d="M92 140l13 10 13-10" />
      </g>
    </svg>
  );
}

export function MomentumIllustration() {
  return (
    <svg
      viewBox="0 0 210 190"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className="editorial-svg story-svg"
      role="img"
      aria-label="Illustration of two teammates lifting a star representing workflow momentum"
    >
      {/* Large central star */}
      <path
        className="svg-lift"
        d="M105 24l13 31 33 3-25 22 7 33-28-17-28 17 7-33-25-22 33-3 13-31z"
        fill="#FFFFFF"
        stroke="#1F241D"
        strokeWidth="2.4"
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* Left teammate */}
      <g stroke="#1F241D" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="56" cy="94" r="16" fill="#FFFFFF" />
        <path d="M47 80c3-6 7-6 9-1 3-6 7-5 8 1" />
        <circle cx="51" cy="94" r="1.4" fill="#1F241D" />
        <circle cx="61" cy="94" r="1.4" fill="#1F241D" />
        <path d="M53 100c2 2 4 2 6 0" />
        <path d="M40 120c2-7 8-10 16-10s14 3 16 10l2 26H38l2-26z" fill="#FFFFFF" />
        <path d="M44 146v22h10v-22M58 146v22h10v-22" fill="#FFFFFF" />
        {/* Reaching arm */}
        <path d="M68 118l18-24" />
      </g>

      {/* Right teammate on step block */}
      <g stroke="#1F241D" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="132" y="142" width="44" height="26" rx="2" fill="#FFFFFF" />
        <circle cx="154" cy="68" r="16" fill="#FFFFFF" />
        <path d="M168 62c6 2 9 8 6 15" />
        <circle cx="149" cy="68" r="1.4" fill="#1F241D" />
        <circle cx="159" cy="68" r="1.4" fill="#1F241D" />
        <path d="M151 74c2 2 4 2 6 0" />
        <path d="M138 94c2-7 8-10 16-10s14 3 16 10l2 26h-36l2-26z" fill="#FFFFFF" />
        <path d="M142 120v22h10v-22M156 120v22h10v-22" fill="#FFFFFF" />
        {/* Reaching arm */}
        <path d="M139 95l-16-16" />
      </g>
    </svg>
  );
}
