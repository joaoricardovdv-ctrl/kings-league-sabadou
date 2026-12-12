import React from 'react';
import { Team } from '../types/tournament';
import { resolveCrestUrl } from '../lib/assets';

interface TeamCrestProps {
  team: Team | null | undefined;
  size?: number;
  className?: string;
}

export const TeamCrest: React.FC<TeamCrestProps> = ({ team, size = 32, className = '' }) => {
  const src = resolveCrestUrl(team?.crestImageKey);
  const bg = team?.primaryColorHex || '#132054';
  const border = team?.secondaryColorHex || '#D4AF37';

  return (
    <div
      style={{
        width: size,
        height: size,
        backgroundColor: bg,
        borderColor: border,
      }}
      className={`shrink-0 overflow-hidden rounded-full border-2 flex items-center justify-center ${className}`}
    >
      {src ? (
        <img
          src={src}
          alt={team?.name ?? 'Escudo'}
          className="h-full w-full object-cover"
          loading="lazy"
        />
      ) : (
        <span
          style={{ fontSize: Math.max(9, Math.round(size * 0.34)) }}
          className="font-heading font-bold text-white tracking-tight"
        >
          {team?.shortName?.slice(0, 3) ?? 'KL'}
        </span>
      )}
    </div>
  );
};
