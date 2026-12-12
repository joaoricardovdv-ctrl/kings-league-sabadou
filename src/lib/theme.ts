import { Team, ThemePreference } from '../types/tournament';

export interface ThemeTokens {
  isDark: boolean;
  bg: string;
  surface: string;
  surfaceElevated: string;
  border: string;
  textPrimary: string;
  textMuted: string;
  accent: string;
  onAccent: string;
  secondaryAccent: string;
  onSecondaryAccent: string;
  watermarkTeam: Team | null;
}

const SABADOU_NAVY = '#132054';
const SABADOU_RED = '#E11D2E';
const SABADOU_ICE = '#94A7CE';
const KINGS_GOLD = '#D4AF37';

function hexToRgb(hex: string): [number, number, number] | null {
  const clean = hex.trim().replace(/^#/, '');
  if (!/^[0-9a-fA-F]{6}$/.test(clean)) return null;
  return [
    parseInt(clean.slice(0, 2), 16),
    parseInt(clean.slice(2, 4), 16),
    parseInt(clean.slice(4, 6), 16),
  ];
}

function relativeLuminance(hex: string): number {
  const rgb = hexToRgb(hex);
  if (!rgb) return 0.2;
  const [r, g, b] = rgb.map((c) => {
    const s = c / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrastingText(hex: string): string {
  return relativeLuminance(hex) > 0.45 ? '#0B1120' : '#FFFFFF';
}

function resolveSafeClubAccent(primary: string, secondary: string, isDark: boolean): string {
  const pLum = relativeLuminance(primary);
  const sLum = relativeLuminance(secondary);
  if (isDark) {
    if (pLum >= 0.12 && pLum <= 0.78) return primary;
    if (sLum >= 0.14 && sLum <= 0.85) return secondary;
    if (pLum < 0.12 && sLum >= 0.12) return secondary;
    return SABADOU_ICE;
  }
  if (pLum >= 0.04 && pLum <= 0.55) return primary;
  if (sLum >= 0.04 && sLum <= 0.55) return secondary;
  return SABADOU_NAVY;
}

export function resolveThemeTokens(
  preference: ThemePreference,
  playerTeam: Team | null,
  isPlayerLoggedIn: boolean
): ThemeTokens {
  const effective: ThemePreference =
    !isPlayerLoggedIn && preference === 'CLUB_CHAMELEON' ? 'CLASSIC_KINGS' : preference;

  const isLight = effective === 'LIGHT';
  const isDark = !isLight;

  let accent = KINGS_GOLD;
  let secondaryAccent = SABADOU_RED;
  let watermarkTeam: Team | null = null;

  if (effective === 'CLUB_CHAMELEON' && playerTeam) {
    const rawPrimary = playerTeam.primaryColorHex || SABADOU_NAVY;
    const rawSecondary = playerTeam.secondaryColorHex || SABADOU_RED;
    accent = resolveSafeClubAccent(rawPrimary, rawSecondary, isDark);
    secondaryAccent =
      rawSecondary.toLowerCase() === accent.toLowerCase()
        ? rawPrimary.toLowerCase() !== accent.toLowerCase()
          ? rawPrimary
          : KINGS_GOLD
        : resolveSafeClubAccent(rawSecondary, rawPrimary, isDark);
    watermarkTeam = playerTeam;
  } else if (effective === 'CLASSIC_KINGS') {
    accent = KINGS_GOLD;
    secondaryAccent = SABADOU_RED;
  } else if (effective === 'DARK') {
    accent = SABADOU_ICE;
    secondaryAccent = SABADOU_RED;
  } else {
    accent = SABADOU_NAVY;
    secondaryAccent = SABADOU_RED;
  }

  return {
    isDark,
    bg: isLight ? '#F4F6FA' : effective === 'CLASSIC_KINGS' ? '#0A0D14' : '#0E131B',
    surface: isLight ? '#FFFFFF' : effective === 'CLASSIC_KINGS' ? '#121722' : '#161D28',
    surfaceElevated: isLight ? '#E8EEF7' : effective === 'CLASSIC_KINGS' ? '#1A2130' : '#1F2837',
    border: isLight ? '#DCE3EE' : '#263142',
    textPrimary: isLight ? '#0F172A' : '#F8FAFC',
    textMuted: isLight ? '#475569' : '#94A3B8',
    accent,
    onAccent: contrastingText(accent),
    secondaryAccent,
    onSecondaryAccent: contrastingText(secondaryAccent),
    watermarkTeam,
  };
}

export function applyThemeCssVars(tokens: ThemeTokens): void {
  const root = document.documentElement;
  root.style.setProperty('--bg', tokens.bg);
  root.style.setProperty('--surface', tokens.surface);
  root.style.setProperty('--surface-elevated', tokens.surfaceElevated);
  root.style.setProperty('--border', tokens.border);
  root.style.setProperty('--text-primary', tokens.textPrimary);
  root.style.setProperty('--text-muted', tokens.textMuted);
  root.style.setProperty('--accent', tokens.accent);
  root.style.setProperty('--on-accent', tokens.onAccent);
  root.style.setProperty('--secondary-accent', tokens.secondaryAccent);
  root.style.setProperty('--on-secondary-accent', tokens.onSecondaryAccent);

  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) {
    metaTheme.setAttribute('content', tokens.bg);
  }
}
