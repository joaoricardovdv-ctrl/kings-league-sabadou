import {
  PlayerWithStats,
  RoundWithMatches,
  Team,
  TeamStanding,
  TournamentSnapshot,
} from '../types/tournament';
import {
  buildBracketCaption,
  buildGeneralCaption,
  buildGroupsCaption,
  buildRankingCaption,
  buildRoundCaption,
  formatGoalDifference,
} from './calculator';
import { resolveCrestUrl } from './assets';

const WIDTH = 1080;
const HEIGHT = 1350;

const C_BG_TOP = '#07090E';
const C_BG_BOT = '#101521';
const C_SURFACE = '#151C2A';
const C_SURFACE_ALT = '#1B2333';
const C_BORDER = '#2B3548';
const C_GOLD = '#D4AF37';
const C_GOLD_SOFT = 'rgba(212, 175, 55, 0.2)';
const C_WHITE = '#FFFFFF';
const C_MUTED = '#94A3B8';
const C_GREEN = '#16A34A';
const C_RED = '#E11D2E';
const C_BLUE = '#38BDF8';

const imageCache = new Map<string, HTMLImageElement | null>();

function loadImage(url: string | null): Promise<HTMLImageElement | null> {
  if (!url) return Promise.resolve(null);
  if (imageCache.has(url)) return Promise.resolve(imageCache.get(url) ?? null);
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      imageCache.set(url, img);
      resolve(img);
    };
    img.onerror = () => {
      imageCache.set(url, null);
      resolve(null);
    };
    img.src = url;
  });
}

function roundRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  ctx.beginPath();
  ctx.roundRect(x, y, w, h, r);
}

function drawBaseTemplate(ctx: CanvasRenderingContext2D, title: string, subtitle: string) {
  const grad = ctx.createLinearGradient(0, 0, 0, HEIGHT);
  grad.addColorStop(0, C_BG_TOP);
  grad.addColorStop(1, C_BG_BOT);
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, WIDTH, HEIGHT);

  ctx.fillStyle = C_GOLD;
  ctx.fillRect(0, 0, WIDTH, 14);

  ctx.fillStyle = C_GOLD_SOFT;
  roundRectPath(ctx, 56, 44, 360, 48, 12);
  ctx.fill();

  ctx.fillStyle = C_GOLD;
  ctx.font = '700 22px "Space Grotesk", sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('KINGS LEAGUE SABADOU', 236, 76);

  ctx.fillStyle = C_WHITE;
  ctx.font = '800 48px "Barlow Condensed", sans-serif';
  ctx.textAlign = 'left';
  ctx.fillText(title, 56, 152);

  ctx.fillStyle = C_MUTED;
  ctx.font = '700 22px "Space Grotesk", sans-serif';
  ctx.fillText(subtitle, 56, 194);
}

function drawFooter(ctx: CanvasRenderingContext2D) {
  ctx.strokeStyle = C_BORDER;
  ctx.lineWidth = 1.5;
  ctx.beginPath();
  ctx.moveTo(56, HEIGHT - 78);
  ctx.lineTo(WIDTH - 56, HEIGHT - 78);
  ctx.stroke();

  ctx.fillStyle = C_GOLD;
  ctx.font = '700 22px "Space Grotesk", sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('KINGS LEAGUE SABADOU · OFICIAL', WIDTH / 2, HEIGHT - 36);
}

async function drawTeamCrest(
  ctx: CanvasRenderingContext2D,
  team: Team,
  cx: number,
  cy: number,
  radius: number
) {
  const url = resolveCrestUrl(team.crestImageKey);
  const img = await loadImage(url);

  ctx.save();
  ctx.beginPath();
  ctx.arc(cx, cy, radius, 0, Math.PI * 2);
  ctx.fillStyle = team.primaryColorHex || '#132054';
  ctx.fill();
  ctx.clip();

  if (img) {
    ctx.drawImage(img, cx - radius, cy - radius, radius * 2, radius * 2);
  } else {
    ctx.fillStyle = C_WHITE;
    ctx.font = `700 ${Math.round(radius * 0.72)}px "Space Grotesk", sans-serif`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(team.shortName.slice(0, 3), cx, cy + 1);
  }
  ctx.restore();

  ctx.beginPath();
  ctx.arc(cx, cy, radius, 0, Math.PI * 2);
  ctx.strokeStyle = team.secondaryColorHex || C_GOLD;
  ctx.lineWidth = 3;
  ctx.stroke();
}

async function drawGroupTable(
  ctx: CanvasRenderingContext2D,
  title: string,
  rows: TeamStanding[],
  topY: number
) {
  const cardHeight = 420;
  ctx.fillStyle = C_SURFACE;
  roundRectPath(ctx, 56, topY, WIDTH - 112, cardHeight, 24);
  ctx.fill();
  ctx.strokeStyle = C_BORDER;
  ctx.lineWidth = 2;
  ctx.stroke();

  ctx.fillStyle = C_SURFACE_ALT;
  roundRectPath(ctx, 56, topY, WIDTH - 112, 74, [24, 24, 0, 0] as unknown as number);
  ctx.fill();

  ctx.fillStyle = C_GOLD;
  ctx.font = '800 32px "Barlow Condensed", sans-serif';
  ctx.textAlign = 'left';
  ctx.fillText(title, 90, topY + 48);

  ctx.fillStyle = C_MUTED;
  ctx.font = '700 22px "Space Grotesk", sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('P', 650, topY + 46);
  ctx.fillText('J', 730, topY + 46);
  ctx.fillText('V', 805, topY + 46);
  ctx.fillText('SG', 920, topY + 46);

  for (let idx = 0; idx < Math.min(rows.length, 3); idx++) {
    const row = rows[idx];
    const rTop = topY + 88 + idx * 106;
    const rCenter = rTop + 50;
    const barColor = row.position <= 2 ? C_GREEN : C_RED;

    ctx.fillStyle = barColor;
    roundRectPath(ctx, 74, rTop + 14, 10, 72, 5);
    ctx.fill();

    ctx.fillStyle = C_WHITE;
    ctx.font = '700 28px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${row.position}`, 116, rCenter + 10);

    await drawTeamCrest(ctx, row.team, 178, rCenter, 28);

    ctx.fillStyle = C_WHITE;
    ctx.font = '700 30px "Plus Jakarta Sans", sans-serif';
    ctx.textAlign = 'left';
    ctx.fillText(row.team.name, 224, rCenter + 10);

    ctx.fillStyle = C_GOLD;
    ctx.font = '800 32px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${row.points}`, 650, rCenter + 10);

    ctx.fillStyle = C_WHITE;
    ctx.font = '600 26px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(`${row.played}`, 730, rCenter + 10);
    ctx.fillText(`${row.wins}`, 805, rCenter + 10);

    ctx.fillStyle = row.goalDifference > 0 ? C_GREEN : row.goalDifference < 0 ? C_RED : C_MUTED;
    ctx.font = '700 28px "Space Grotesk", sans-serif';
    ctx.fillText(formatGoalDifference(row.goalDifference), 920, rCenter + 10);
  }
}

export async function renderGroupsCanvas(snapshot: TournamentSnapshot): Promise<HTMLCanvasElement> {
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH;
  canvas.height = HEIGHT;
  const ctx = canvas.getContext('2d')!;
  drawBaseTemplate(ctx, 'CLASSIFICAÇÃO POR GRUPOS', 'FASE CLASSIFICATÓRIA · 1º E 2º TURNO');
  await drawGroupTable(ctx, 'GRUPO A', snapshot.groupAStandings, 250);
  await drawGroupTable(ctx, 'GRUPO B', snapshot.groupBStandings, 720);
  drawFooter(ctx);
  return canvas;
}

export async function renderGeneralCanvas(snapshot: TournamentSnapshot): Promise<HTMLCanvasElement> {
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH;
  canvas.height = HEIGHT;
  const ctx = canvas.getContext('2d')!;
  drawBaseTemplate(ctx, 'CLASSIFICAÇÃO GERAL', 'TODOS OS CLUBES · CRITÉRIO SG');

  ctx.fillStyle = C_SURFACE;
  roundRectPath(ctx, 56, 240, WIDTH - 112, 920, 24);
  ctx.fill();
  ctx.strokeStyle = C_BORDER;
  ctx.lineWidth = 2;
  ctx.stroke();

  ctx.fillStyle = C_SURFACE_ALT;
  roundRectPath(ctx, 56, 240, WIDTH - 112, 76, 24);
  ctx.fill();

  ctx.fillStyle = C_MUTED;
  ctx.font = '700 24px "Space Grotesk", sans-serif';
  ctx.textAlign = 'left';
  ctx.fillText('#', 88, 288);
  ctx.fillText('CLUBE', 150, 288);
  ctx.textAlign = 'center';
  ctx.fillText('P', 650, 288);
  ctx.fillText('J', 725, 288);
  ctx.fillText('V', 795, 288);
  ctx.fillText('GP', 870, 288);
  ctx.fillText('SG', 960, 288);

  const rowH = 134;
  for (let idx = 0; idx < Math.min(snapshot.standings.length, 6); idx++) {
    const row = snapshot.standings[idx];
    const yTop = 326 + idx * rowH;
    const yCenter = yTop + rowH / 2;

    ctx.fillStyle = row.position === 1 ? C_GOLD : C_MUTED;
    ctx.font = '700 30px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${row.position}`, 96, yCenter + 10);

    await drawTeamCrest(ctx, row.team, 178, yCenter, 30);

    ctx.fillStyle = C_WHITE;
    ctx.font = '700 30px "Plus Jakarta Sans", sans-serif';
    ctx.textAlign = 'left';
    ctx.fillText(`${row.team.name} (${row.team.groupCode})`, 224, yCenter + 10);

    ctx.fillStyle = C_GOLD;
    ctx.font = '800 32px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${row.points}`, 650, yCenter + 10);

    ctx.fillStyle = C_WHITE;
    ctx.font = '600 28px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(`${row.played}`, 725, yCenter + 10);
    ctx.fillText(`${row.wins}`, 795, yCenter + 10);
    ctx.fillText(`${row.goalsFor}`, 870, yCenter + 10);

    ctx.fillStyle = row.goalDifference > 0 ? C_GREEN : row.goalDifference < 0 ? C_RED : C_MUTED;
    ctx.font = '700 30px "Space Grotesk", sans-serif';
    ctx.fillText(formatGoalDifference(row.goalDifference), 960, yCenter + 10);

    if (idx < 5) {
      ctx.strokeStyle = C_BORDER;
      ctx.lineWidth = 1.5;
      ctx.beginPath();
      ctx.moveTo(80, yTop + rowH);
      ctx.lineTo(WIDTH - 80, yTop + rowH);
      ctx.stroke();
    }
  }

  drawFooter(ctx);
  return canvas;
}

export async function renderRoundCanvas(rwm: RoundWithMatches): Promise<HTMLCanvasElement> {
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH;
  canvas.height = HEIGHT;
  const ctx = canvas.getContext('2d')!;
  const stageLabel =
    rwm.round.stage === 'PLAYOFF'
      ? `FASE MATA-MATA · ${rwm.round.dateLabel.toUpperCase()}`
      : `${rwm.round.turnNumber === 2 ? '2º TURNO' : '1º TURNO'} · ${rwm.round.dateLabel.toUpperCase()}`;

  drawBaseTemplate(ctx, rwm.round.title.toUpperCase(), stageLabel);

  const matches = rwm.matches.slice(0, 4);
  const cardH = matches.length <= 2 ? 320 : 240;
  const startY = 260;

  for (let idx = 0; idx < matches.length; idx++) {
    const md = matches[idx];
    const top = startY + idx * (cardH + 28);
    ctx.fillStyle = C_SURFACE;
    roundRectPath(ctx, 56, top, WIDTH - 112, cardH, 24);
    ctx.fill();
    ctx.strokeStyle = rwm.round.stage === 'PLAYOFF' ? C_GOLD : C_BORDER;
    ctx.lineWidth = 2.5;
    ctx.stroke();

    const cy = top + cardH / 2;
    const badge =
      md.match.playoffSlot === 'SF1'
        ? 'SEMIFINAL 1'
        : md.match.playoffSlot === 'SF2'
          ? 'SEMIFINAL 2'
          : md.match.playoffSlot === 'FINAL'
            ? 'GRANDE FINAL'
            : `JOGO ${idx + 1} · ${md.match.scheduledTime}`;

    ctx.fillStyle = C_GOLD;
    ctx.font = '700 22px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(badge, WIDTH / 2, top + 42);

    await drawTeamCrest(ctx, md.homeTeam, 220, cy - 6, 44);
    ctx.fillStyle = C_WHITE;
    ctx.font = '700 28px "Space Grotesk", sans-serif';
    ctx.fillText(md.homeTeam.shortName, 220, cy + 72);

    await drawTeamCrest(ctx, md.awayTeam, WIDTH - 220, cy - 6, 44);
    ctx.fillStyle = C_WHITE;
    ctx.fillText(md.awayTeam.shortName, WIDTH - 220, cy + 72);

    ctx.fillStyle = C_WHITE;
    ctx.font = '800 68px "Barlow Condensed", sans-serif';
    ctx.fillText(`${md.homeGoals} - ${md.awayGoals}`, WIDTH / 2, cy + 20);

    if (md.hasShootout) {
      ctx.fillStyle = C_BLUE;
      ctx.font = '700 24px "Space Grotesk", sans-serif';
      ctx.fillText(`SHOOTOUT ${md.homeShootout} - ${md.awayShootout}`, WIDTH / 2, cy + 68);
    }
  }

  drawFooter(ctx);
  return canvas;
}

export async function renderBracketCanvas(snapshot: TournamentSnapshot): Promise<HTMLCanvasElement> {
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH;
  canvas.height = HEIGHT;
  const ctx = canvas.getContext('2d')!;
  drawBaseTemplate(ctx, 'CHAVEAMENTO MATA-MATA', 'SEMIFINAIS E GRANDE FINAL');

  const slots = [
    { item: snapshot.playoffBracket.semi1, y: 260, isFinal: false },
    { item: snapshot.playoffBracket.semi2, y: 540, isFinal: false },
    { item: snapshot.playoffBracket.finalMatch, y: 840, isFinal: true },
  ];

  for (const s of slots) {
    const h = s.isFinal ? 250 : 220;
    ctx.fillStyle = s.isFinal ? '#1F1B12' : C_SURFACE;
    roundRectPath(ctx, 56, s.y, WIDTH - 112, h, 24);
    ctx.fill();
    ctx.strokeStyle = s.isFinal ? C_GOLD : C_BORDER;
    ctx.lineWidth = s.isFinal ? 3 : 2;
    ctx.stroke();

    ctx.fillStyle = C_GOLD;
    ctx.font = '700 24px "Space Grotesk", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(s.item.label.toUpperCase(), WIDTH / 2, s.y + 46);

    const md = s.item.matchDetails;
    const score = md ? `${md.homeGoals} - ${md.awayGoals}` : 'VS';
    ctx.fillStyle = C_WHITE;
    ctx.font = '800 54px "Barlow Condensed", sans-serif';
    ctx.fillText(score, WIDTH / 2, s.y + 132);

    ctx.font = '700 26px "Plus Jakarta Sans", sans-serif';
    ctx.textAlign = 'left';
    ctx.fillText(s.item.homeLabel, 96, s.y + 126);
    ctx.textAlign = 'right';
    ctx.fillText(s.item.awayLabel, WIDTH - 96, s.y + 126);

    if (s.item.winnerTeam) {
      ctx.fillStyle = C_GREEN;
      ctx.font = '700 22px "Space Grotesk", sans-serif';
      ctx.textAlign = 'center';
      const prefix = s.isFinal ? '🏆 CAMPEÃO: ' : 'CLASSIFICADO: ';
      ctx.fillText(`${prefix}${s.item.winnerTeam.name.toUpperCase()}`, WIDTH / 2, s.y + h - 28);
    }
  }

  drawFooter(ctx);
  return canvas;
}

export async function renderRankingCanvas(
  isTopScorers: boolean,
  players: PlayerWithStats[]
): Promise<HTMLCanvasElement> {
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH;
  canvas.height = HEIGHT;
  const ctx = canvas.getContext('2d')!;
  drawBaseTemplate(
    ctx,
    isTopScorers ? 'TOP ARTILHARIA' : 'TOP ASSISTÊNCIAS',
    isTopScorers ? 'MAIORES GOLEADORES DA TEMPORADA' : 'MAIORES GARÇONS DA TEMPORADA'
  );

  const top3 = players.slice(0, 3);
  for (let idx = 0; idx < top3.length; idx++) {
    const pws = top3[idx];
    const top = 280 + idx * 290;
    const isFirst = idx === 0;

    ctx.fillStyle = isFirst ? '#201B11' : C_SURFACE;
    roundRectPath(ctx, 56, top, WIDTH - 112, 240, 26);
    ctx.fill();
    ctx.strokeStyle = isFirst ? C_GOLD : C_BORDER;
    ctx.lineWidth = isFirst ? 3 : 2;
    ctx.stroke();

    const cy = top + 120;
    ctx.fillStyle = isFirst ? C_GOLD : C_MUTED;
    ctx.font = '800 58px "Barlow Condensed", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${idx + 1}º`, 124, cy + 18);

    if (pws.team) {
      await drawTeamCrest(ctx, pws.team, 224, cy, 42);
    }

    ctx.fillStyle = C_WHITE;
    ctx.font = '700 36px "Plus Jakarta Sans", sans-serif';
    ctx.textAlign = 'left';
    ctx.fillText(pws.player.name, 290, cy - 4);

    ctx.fillStyle = C_MUTED;
    ctx.font = '600 24px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(pws.team?.name ?? 'Sem Clube', 290, cy + 36);

    const val = isTopScorers ? pws.goals : pws.assists;
    ctx.fillStyle = isFirst ? C_GOLD : C_WHITE;
    ctx.font = '800 62px "Barlow Condensed", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${val}`, WIDTH - 138, cy + 12);

    ctx.fillStyle = C_MUTED;
    ctx.font = '700 20px "Space Grotesk", sans-serif';
    ctx.fillText(isTopScorers ? 'GOLS' : 'ASSIST.', WIDTH - 138, cy + 44);
  }

  drawFooter(ctx);
  return canvas;
}

export async function shareCanvasCard(
  canvas: HTMLCanvasElement,
  caption: string,
  filePrefix: string
): Promise<'shared' | 'downloaded'> {
  const blob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob((b) => resolve(b), 'image/png', 0.95)
  );
  if (!blob) throw new Error('Falha ao gerar imagem do card.');

  const fileName = `${filePrefix}_${Date.now()}.png`;
  const file = new File([blob], fileName, { type: 'image/png' });

  // Copy caption to clipboard best-effort for easy WhatsApp/Instagram pasting
  try {
    await navigator.clipboard.writeText(caption);
  } catch {
    // ignore clipboard restrictions
  }

  if (typeof navigator.share === 'function') {
    const canShareFiles =
      typeof navigator.canShare === 'function' ? navigator.canShare({ files: [file] }) : false;
    if (canShareFiles) {
      try {
        await navigator.share({
          title: 'Kings League Sabadou',
          text: caption,
          files: [file],
        });
        return 'shared';
      } catch (err) {
        if ((err as Error)?.name === 'AbortError') {
          return 'shared';
        }
      }
    }
  }

  // Fallback: trigger PNG download
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 4000);
  return 'downloaded';
}

export const ShareCaptions = {
  groups: buildGroupsCaption,
  general: buildGeneralCaption,
  round: buildRoundCaption,
  bracket: buildBracketCaption,
  ranking: buildRankingCaption,
};
