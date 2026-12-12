export const DEFAULT_POSTER_URL = '/images/kings_sabadou_poster.jpg';

const CREST_MAP: Record<string, string> = {
  'drawable:crest_sabadou': '/images/crest_sabadou.png',
  'drawable:crest_imperio': '/images/crest_imperio.png',
  'drawable:crest_esmeralda': '/images/crest_esmeralda.png',
  'drawable:crest_cyber': '/images/crest_cyber.png',
  'drawable:crest_furia': '/images/crest_furia.jpg',
  'drawable:crest_atletico': '/images/crest_atletico.jpg',
  'drawable:crest_aguia': '/images/crest_atletico.jpg',
};

export const BUNDLED_CREST_OPTIONS: { key: string; label: string; src: string }[] = [
  { key: 'drawable:crest_sabadou', label: 'Sabadou', src: '/images/crest_sabadou.png' },
  { key: 'drawable:crest_imperio', label: 'Império', src: '/images/crest_imperio.png' },
  { key: 'drawable:crest_esmeralda', label: 'Esmeralda', src: '/images/crest_esmeralda.png' },
  { key: 'drawable:crest_cyber', label: 'Cyber', src: '/images/crest_cyber.png' },
  { key: 'drawable:crest_furia', label: 'Fúria', src: '/images/crest_furia.jpg' },
  { key: 'drawable:crest_atletico', label: 'Águia', src: '/images/crest_atletico.jpg' },
];

export function resolveCrestUrl(crestImageKey: string | null | undefined): string | null {
  if (!crestImageKey) return null;
  if (crestImageKey.startsWith('http://') || crestImageKey.startsWith('https://') || crestImageKey.startsWith('/')) {
    return crestImageKey;
  }
  return CREST_MAP[crestImageKey] ?? null;
}

export function resolvePosterUrl(customPosterUrl: string | null | undefined): string {
  if (customPosterUrl && (customPosterUrl.startsWith('http://') || customPosterUrl.startsWith('https://'))) {
    return customPosterUrl;
  }
  return DEFAULT_POSTER_URL;
}
