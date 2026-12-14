/**
 * Fundo ocre com engrenagens e hexágonos (login). SVG inline, sem arquivo externo.
 * Cores do guia: engrenagens #A8691F, hexágonos #9E7A16. Trocar pelo vetor oficial quando chegar.
 */
export function GearPattern() {
  return (
    <svg aria-hidden="true" className="pointer-events-none absolute inset-0 size-full" preserveAspectRatio="xMidYMid slice">
      <defs>
        <pattern id="impactar-gears" width="240" height="240" patternUnits="userSpaceOnUse" patternTransform="scale(1.5) rotate(-8)">
          <g fill="none" strokeWidth="6" opacity="0.35">
            <g stroke="#A8691F" transform="translate(60 60)">
              <circle r="26" />
              <circle r="9" />
              {Array.from({ length: 8 }, (_, i) => (
                <rect key={i} x="-6" y="-38" width="12" height="13" rx="2" fill="#A8691F" stroke="none" transform={`rotate(${i * 45})`} />
              ))}
            </g>
            <g stroke="#A8691F" transform="translate(178 170) rotate(20)">
              <circle r="18" />
              <circle r="6" />
              {Array.from({ length: 6 }, (_, i) => (
                <rect key={i} x="-5" y="-28" width="10" height="11" rx="2" fill="#A8691F" stroke="none" transform={`rotate(${i * 60})`} />
              ))}
            </g>
            <polygon stroke="#9E7A16" points="180,30 205,44 205,72 180,86 155,72 155,44" />
            <polygon stroke="#9E7A16" points="60,150 80,161 80,184 60,195 40,184 40,161" />
          </g>
        </pattern>
      </defs>
      <rect width="100%" height="100%" fill="url(#impactar-gears)" />
    </svg>
  );
}
