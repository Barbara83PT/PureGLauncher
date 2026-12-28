(() => {
  'use strict';

  const ASSET_BASE = '../../app/src/main/assets/minimal_sky/';

  const ASSETS = {
    cumulus: ASSET_BASE + 'pack_06_upper_clouds.webp',
    stormCloud: ASSET_BASE + 'pack_07_storm_canopy.webp',
    lightningFork: ASSET_BASE + 'pack_08_forked_lightning.webp',
    mist: ASSET_BASE + 'pack_05_low_mist.webp',
    rain: ASSET_BASE + 'pack_rain_curtains.webp',
    snow: ASSET_BASE + 'pack_winter_snow_sky.webp',
    sunDay: ASSET_BASE + 'sprite_01_sun_day.webp',
    sunGolden: ASSET_BASE + 'sprite_02_sun_golden.webp',
    moonFull: ASSET_BASE + 'sprite_03_moon_full.webp',
  };

  /* =====================================================================
     TEXTURAS PROCEDURAIS 100% OFFLINE (GRANIZO E GRÃOS DE NEVE)
     Geradas em <canvas> offscreen com wrap toroidal sem costuras.
     ===================================================================== */
  function mulberry32(seed) {
    let a = seed >>> 0;
    return () => {
      a |= 0;
      a = (a + 0x6d2b79f5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  function buildHailDataUri(size, count, opts) {
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    const g = c.getContext('2d');
    const rnd = mulberry32(opts.seed || 9601);

    for (let i = 0; i < count; i++) {
      const x = rnd() * size;
      const y = rnd() * size;
      const r = opts.minR + rnd() * (opts.maxR - opts.minR);
      const streak = opts.minLen + rnd() * (opts.maxLen - opts.minLen);
      const alpha = opts.minAlpha + rnd() * (opts.maxAlpha - opts.minAlpha);

      // Wrap toroidal em 3x3 para evitar cortes nas bordas do tile
      for (let ox = -size; ox <= size; ox += size) {
        for (let oy = -size; oy <= size; oy += size) {
          const px = x + ox;
          const py = y + oy;
          if (px < -16 || px > size + 16 || py < -20 || py > size + 20) continue;

          // Cauda muito curta e discreta em branco-prateado/azulado translúcido
          const grad = g.createLinearGradient(px, py - streak, px, py + r * 0.4);
          grad.addColorStop(0, 'rgba(186, 224, 248, 0)');
          grad.addColorStop(0.55, `rgba(206, 232, 250, ${(alpha * 0.34).toFixed(3)})`);
          grad.addColorStop(1, `rgba(232, 244, 255, ${(alpha * 0.74).toFixed(3)})`);

          g.strokeStyle = grad;
          g.lineWidth = r * 1.15;
          g.lineCap = 'round';
          g.beginPath();
          g.moveTo(px, py - streak);
          g.lineTo(px, py);
          g.stroke();

          // Pequeno grão de gelo translúcido (2–4 px de largura máxima)
          g.fillStyle = `rgba(228, 242, 255, ${(alpha * 0.88).toFixed(3)})`;
          g.beginPath();
          g.ellipse(px, py, r * 0.88, r * 1.15, 0, 0, Math.PI * 2);
          g.fill();
        }
      }
    }
    return c.toDataURL('image/png');
  }

  function buildSnowGrainsDataUri(size, count, seed) {
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    const g = c.getContext('2d');
    const rnd = mulberry32(seed || 7701);

    for (let i = 0; i < count; i++) {
      const x = rnd() * size;
      const y = rnd() * size;
      const r = 0.55 + rnd() * 0.55;
      const alpha = 0.24 + rnd() * 0.30;

      for (let ox = -size; ox <= size; ox += size) {
        for (let oy = -size; oy <= size; oy += size) {
          const px = x + ox;
          const py = y + oy;
          if (px < -4 || px > size + 4 || py < -4 || py > size + 4) continue;

          g.fillStyle = `rgba(226, 240, 255, ${alpha.toFixed(3)})`;
          g.beginPath();
          g.arc(px, py, r, 0, Math.PI * 2);
          g.fill();
        }
      }
    }
    return c.toDataURL('image/png');
  }

  let PROCEDURAL_CACHE = null;
  function getProceduralTextures() {
    if (PROCEDURAL_CACHE) return PROCEDURAL_CACHE;
    PROCEDURAL_CACHE = {
      hailFar: buildHailDataUri(360, 44, {
        seed: 9611,
        minR: 0.70,
        maxR: 1.25,
        minLen: 3.0,
        maxLen: 6.5,
        minAlpha: 0.38,
        maxAlpha: 0.68,
      }),
      hailNear: buildHailDataUri(520, 28, {
        seed: 9927,
        minR: 1.10,
        maxR: 1.85,
        minLen: 5.0,
        maxLen: 10.0,
        minAlpha: 0.46,
        maxAlpha: 0.76,
      }),
      snowGrains: buildSnowGrainsDataUri(300, 34, 7731),
    };
    return PROCEDURAL_CACHE;
  }

  /* =====================================================================
     AS 10 FASES DE CÉU REAIS + TRANSPARENTE
     Cada fase posiciona naturalmente o Sol ou a Lua reais de minimal_sky/.
     ===================================================================== */
  const SKY_PHASES = [
    {
      id: 'noite',
      label: 'Noite',
      clock: '01:30',
      file: ASSET_BASE + 'sky_01_noite.webp',
      astroX: '76%',
      astroY: '24%',
      starMult: 1.0,
      starCount: 64,
      allowShootingStars: true,
      celestial: { src: ASSETS.moonFull, size: '14%', baseOpacity: 0.94 },
    },
    {
      id: 'alvorada',
      label: 'Alvorada',
      clock: '05:15',
      file: ASSET_BASE + 'sky_01b_alvorada.webp',
      astroX: '24%',
      astroY: '30%',
      starMult: 0.62,
      starCount: 38,
      allowShootingStars: true,
      celestial: { src: ASSETS.moonFull, size: '12.5%', baseOpacity: 0.68 },
    },
    {
      id: 'amanhecer',
      label: 'Amanhecer',
      clock: '06:15',
      file: ASSET_BASE + 'sky_02_amanhecer.webp',
      astroX: '22%',
      astroY: '56%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunGolden, size: '25%', baseOpacity: 0.94 },
    },
    {
      id: 'manha_cedo',
      label: 'Manhã Cedo',
      clock: '07:30',
      file: ASSET_BASE + 'sky_02b_manha_cedo.webp',
      astroX: '28%',
      astroY: '42%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunGolden, size: '23%', baseOpacity: 0.88 },
    },
    {
      id: 'manha',
      label: 'Manhã',
      clock: '09:15',
      file: ASSET_BASE + 'sky_03_manha.webp',
      astroX: '34%',
      astroY: '26%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunDay, size: '21%', baseOpacity: 0.84 },
    },
    {
      id: 'meio_dia',
      label: 'Dia / Meio-dia',
      clock: '12:30',
      file: ASSET_BASE + 'sky_04_dia_meio_dia.webp',
      astroX: '68%',
      astroY: '20%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunDay, size: '20%', baseOpacity: 0.82 },
    },
    {
      id: 'tarde',
      label: 'Tarde',
      clock: '16:00',
      file: ASSET_BASE + 'sky_05_tarde.webp',
      astroX: '74%',
      astroY: '28%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunDay, size: '21%', baseOpacity: 0.84 },
    },
    {
      id: 'fim_tarde',
      label: 'Fim de Tarde',
      clock: '17:30',
      file: ASSET_BASE + 'sky_05b_fim_de_tarde.webp',
      astroX: '76%',
      astroY: '42%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunGolden, size: '24%', baseOpacity: 0.90 },
    },
    {
      id: 'por_do_sol',
      label: 'Pôr do Sol',
      clock: '18:35',
      file: ASSET_BASE + 'sky_06_por_do_sol.webp',
      astroX: '78%',
      astroY: '56%',
      starMult: 0,
      starCount: 0,
      allowShootingStars: false,
      celestial: { src: ASSETS.sunGolden, size: '26%', baseOpacity: 0.96 },
    },
    {
      id: 'crepusculo',
      label: 'Crepúsculo',
      clock: '19:20',
      file: ASSET_BASE + 'sky_06b_crepusculo.webp',
      astroX: '74%',
      astroY: '26%',
      starMult: 0.52,
      starCount: 32,
      allowShootingStars: true,
      celestial: { src: ASSETS.moonFull, size: '13.5%', baseOpacity: 0.72 },
    },
    {
      id: 'transparente',
      label: 'Transparente',
      clock: '12:30',
      file: '',
      astroX: '68%',
      astroY: '24%',
      starMult: 0.85,
      starCount: 54,
      allowShootingStars: true,
      celestial: { src: ASSETS.sunDay, size: '21%', baseOpacity: 0.88, isMoon: false },
    },
  ];

  /* =====================================================================
     CATÁLOGO 1: OS 28 CÓDIGOS WMO DO OPEN-METEO (6 FAMÍLIAS)
     - Sol e Lua estritamente atrás das nuvens (oclusão natural, sem buraco);
     - Zero disco solar/lunar em Encoberto, Nevoeiro, Chuva, Neve e Trovoada;
     - Chuva abrandada (~2.2x) para queda calma e fluida em TV;
     - Granizo dedicado (WMO 96, 99) ligeiramente mais rápido e seco que a chuva.
     ===================================================================== */
  const WMO_28_FAMILIES = [
    {
      index: 'Família 01',
      title: 'Limpo & Nuvens',
      meta: '4 códigos · WMO 0–3',
      gridClass: '',
      cards: [
        {
          code: 'WMO 0',
          label: 'Céu limpo',
          temp: '22 °C',
          clearBreathe: true,
          celestialVis: 1.0,
          tint: 'linear-gradient(to bottom, rgba(14, 74, 158, 0.06) 0%, rgba(186, 224, 255, 0.12) 100%)',
        },
        {
          code: 'WMO 1',
          label: 'Predominantemente limpo',
          temp: '21 °C',
          clearBreathe: true,
          celestialVis: 0.96,
          tint: 'linear-gradient(to bottom, rgba(16, 78, 160, 0.05) 0%, rgba(196, 228, 255, 0.14) 100%)',
          cumulus: { opacity: 0.44, paneBOpacity: 0.68, filter: 'brightness(1.06) contrast(1.02)', transform: 'scale(1.12)', dur: '136s' },
        },
        {
          code: 'WMO 2',
          label: 'Parcialmente nublado',
          temp: '20 °C',
          clearBreathe: true,
          celestialVis: 0.92,
          tint: 'linear-gradient(to bottom, rgba(18, 72, 148, 0.06) 0%, rgba(200, 226, 250, 0.15) 100%)',
          cumulus: { opacity: 0.98, paneBOpacity: 0.68, filter: 'brightness(1.02) contrast(1.12)', transform: 'scale(1.04)', dur: '118s' },
        },
        {
          code: 'WMO 3',
          label: 'Encoberto',
          temp: '18 °C',
          celestialVis: 0.62,
          celestialBlur: '6px',
          celestialContrast: 0.78,
          tint: 'linear-gradient(to bottom, rgba(118, 130, 144, 0.44) 0%, rgba(176, 186, 198, 0.50) 100%)',
          cumulus: { opacity: 0.38, filter: 'saturate(0.18) brightness(0.94)', dur: '126s' },
          stormCloud: { opacity: 0.58, filter: 'saturate(0.12) brightness(1.12) contrast(0.86)', dur: '88s' },
        },
      ],
    },
    {
      index: 'Família 02',
      title: 'Nevoeiro & Neblina',
      meta: '2 códigos · WMO 45, 48',
      gridClass: 'cols-2',
      cards: [
        {
          code: 'WMO 45',
          label: 'Nevoeiro',
          temp: '13 °C',
          celestialVis: 0.56,
          celestialBlur: '9px',
          celestialContrast: 0.72,
          tint: 'linear-gradient(to bottom, rgba(172, 182, 194, 0.52) 0%, rgba(206, 214, 222, 0.64) 62%, rgba(218, 224, 230, 0.72) 100%)',
          stormCloud: { opacity: 0.24, filter: 'saturate(0.05) brightness(1.20) contrast(0.72)', dur: '90s' },
          mist: { opacity: 0.88, filter: 'saturate(0.08) brightness(1.12) contrast(0.82)', dur: '150s' },
        },
        {
          code: 'WMO 48',
          label: 'Nevoeiro com sincelo',
          temp: '2 °C',
          celestialVis: 0.54,
          celestialBlur: '9px',
          celestialContrast: 0.72,
          tint: 'linear-gradient(to bottom, rgba(154, 178, 202, 0.54) 0%, rgba(190, 212, 232, 0.66) 60%, rgba(208, 226, 242, 0.74) 100%)',
          stormCloud: { opacity: 0.26, filter: 'saturate(0.35) brightness(1.16) hue-rotate(8deg) contrast(0.74)', dur: '90s' },
          mist: { opacity: 0.90, filter: 'sepia(0.18) hue-rotate(175deg) saturate(1.25) brightness(1.10) contrast(0.85)', dur: '156s' },
        },
      ],
    },
    {
      index: 'Família 03',
      title: 'Chuvisco, Chuva & Aguaceiros',
      meta: '9 códigos · WMO 51–55, 61–65, 80–82',
      gridClass: '',
      cards: [
        {
          code: 'WMO 51',
          label: 'Chuvisco fraco',
          temp: '16 °C',
          celestialVis: 0.56,
          celestialBlur: '7px',
          celestialContrast: 0.76,
          tint: 'linear-gradient(to bottom, rgba(102, 116, 134, 0.44) 0%, rgba(146, 160, 176, 0.50) 100%)',
          stormCloud: { opacity: 0.44, filter: 'saturate(0.20) brightness(1.06) contrast(0.86)', dur: '86s' },
          mist: { opacity: 0.30, filter: 'saturate(0.15) brightness(1.02)', dur: '148s' },
          rainFar: { opacity: 0.22, size: '340px 340px', dur: '4.4s', dy: 340, dx: -14 },
        },
        {
          code: 'WMO 53',
          label: 'Chuvisco moderado',
          temp: '16 °C',
          celestialVis: 0.52,
          celestialBlur: '7.5px',
          celestialContrast: 0.74,
          tint: 'linear-gradient(to bottom, rgba(84, 98, 116, 0.48) 0%, rgba(128, 142, 158, 0.54) 100%)',
          stormCloud: { opacity: 0.56, filter: 'saturate(0.22) brightness(0.96) contrast(0.92)', dur: '82s' },
          mist: { opacity: 0.36, filter: 'saturate(0.18) brightness(0.96)', dur: '144s' },
          rainFar: { opacity: 0.36, size: '380px 380px', dur: '3.8s', dy: 380, dx: -18 },
        },
        {
          code: 'WMO 55',
          label: 'Chuvisco denso',
          temp: '15 °C',
          celestialVis: 0.48,
          celestialBlur: '8px',
          celestialContrast: 0.72,
          tint: 'linear-gradient(to bottom, rgba(66, 80, 98, 0.54) 0%, rgba(108, 122, 138, 0.58) 100%)',
          stormCloud: { opacity: 0.68, filter: 'saturate(0.25) brightness(0.88) contrast(0.96)', dur: '78s' },
          mist: { opacity: 0.42, filter: 'saturate(0.20) brightness(0.90)', dur: '140s' },
          rainFar: { opacity: 0.52, size: '420px 420px', dur: '3.3s', dy: 420, dx: -22 },
        },
        {
          code: 'WMO 61',
          label: 'Chuva fraca',
          temp: '15 °C',
          celestialVis: 0.50,
          celestialBlur: '7.5px',
          celestialContrast: 0.74,
          tint: 'linear-gradient(to bottom, rgba(62, 78, 98, 0.48) 0%, rgba(102, 118, 138, 0.52) 100%)',
          stormCloud: { opacity: 0.58, filter: 'saturate(0.28) brightness(0.88) contrast(0.98)', dur: '76s' },
          mist: { opacity: 0.22, filter: 'saturate(0.22) brightness(0.92)', dur: '142s' },
          rainFar: { opacity: 0.44, size: '440px 440px', transform: 'skewX(-5deg) scale(1.08)', dur: '3.2s', dy: 440, dx: -32 },
          rainNear: { opacity: 0.26, size: '640px 640px', transform: 'skewX(-5deg) scale(1.08)', dur: '2.2s', dy: 640, dx: -48, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 63',
          label: 'Chuva moderada',
          temp: '14 °C',
          celestialVis: 0.46,
          celestialBlur: '8.5px',
          celestialContrast: 0.70,
          tint: 'linear-gradient(to bottom, rgba(44, 58, 78, 0.50) 0%, rgba(78, 94, 114, 0.52) 100%)',
          stormCloud: { opacity: 0.70, filter: 'saturate(0.30) brightness(0.80) contrast(1.05)', dur: '70s' },
          mist: { opacity: 0.26, filter: 'saturate(0.24) brightness(0.84)', dur: '138s' },
          rainFar: { opacity: 0.64, size: '460px 460px', transform: 'skewX(-8deg) scale(1.10)', dur: '2.6s', dy: 460, dx: -52 },
          rainNear: { opacity: 0.46, size: '700px 700px', transform: 'skewX(-8deg) scale(1.10)', dur: '1.8s', dy: 700, dx: -80, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 65',
          label: 'Chuva forte',
          temp: '13 °C',
          celestialVis: 0.42,
          celestialBlur: '9.5px',
          celestialContrast: 0.68,
          tint: 'linear-gradient(to bottom, rgba(26, 36, 52, 0.56) 0%, rgba(52, 66, 86, 0.54) 100%)',
          stormCloud: { opacity: 0.82, filter: 'saturate(0.32) brightness(0.68) contrast(1.12)', dur: '64s' },
          mist: { opacity: 0.30, filter: 'saturate(0.25) brightness(0.76)', dur: '134s' },
          rainFar: { opacity: 0.82, size: '480px 480px', transform: 'skewX(-11deg) scale(1.14)', dur: '2.1s', dy: 480, dx: -72 },
          rainNear: { opacity: 0.68, size: '740px 740px', transform: 'skewX(-11deg) scale(1.14)', dur: '1.45s', dy: 740, dx: -112, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 80',
          label: 'Aguaceiros fracos',
          temp: '17 °C',
          celestialVis: 0.82,
          celestialBlur: '1.5px',
          celestialContrast: 0.94,
          tint: 'linear-gradient(125deg, rgba(48, 86, 134, 0.20) 0%, rgba(68, 84, 106, 0.46) 100%)',
          sunBreak: { opacity: 0.52, background: 'radial-gradient(ellipse 48% 58% at 22% 38%, rgba(255, 246, 224, 0.65) 0%, rgba(214, 234, 255, 0.25) 45%, transparent 78%)' },
          cumulus: { opacity: 0.48, filter: 'brightness(0.98) contrast(1.06)', transform: 'scale(1.08)', dur: '116s' },
          stormCloud: { opacity: 0.54, filter: 'saturate(0.28) brightness(0.88) contrast(1.04)', mask: 'linear-gradient(to right, transparent 5%, rgba(0,0,0,0.95) 48%)', dur: '78s' },
          rainFar: { opacity: 0.42, size: '440px 440px', mask: 'linear-gradient(to right, transparent 10%, rgba(0,0,0,0.85) 55%, rgba(0,0,0,0.95) 100%)', dur: '2.9s', dy: 440, dx: -36 },
        },
        {
          code: 'WMO 81',
          label: 'Aguaceiros moderados',
          temp: '16 °C',
          celestialVis: 0.74,
          celestialBlur: '2.5px',
          celestialContrast: 0.90,
          tint: 'linear-gradient(120deg, rgba(64, 88, 118, 0.32) 0%, rgba(36, 48, 66, 0.56) 100%)',
          sunBreak: { opacity: 0.44, background: 'radial-gradient(ellipse 42% 52% at 18% 42%, rgba(235, 244, 255, 0.62) 0%, rgba(180, 204, 232, 0.22) 50%, transparent 80%)' },
          stormCloud: { opacity: 0.72, filter: 'saturate(0.32) brightness(0.80) contrast(1.12)', mask: 'linear-gradient(to right, rgba(0,0,0,0.22) 0%, rgba(0,0,0,0.96) 46%)', dur: '70s' },
          rainFar: { opacity: 0.64, size: '460px 460px', transform: 'skewX(-9deg) scale(1.10)', mask: 'linear-gradient(to right, rgba(0,0,0,0.22) 0%, rgba(0,0,0,0.92) 50%, rgba(0,0,0,0.95) 100%)', dur: '2.4s', dy: 460, dx: -56 },
          rainNear: { opacity: 0.40, size: '680px 680px', transform: 'skewX(-9deg) scale(1.10)', mask: 'linear-gradient(to right, transparent 15%, rgba(0,0,0,0.9) 60%)', dur: '1.65s', dy: 680, dx: -84, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 82',
          label: 'Aguaceiros violentos',
          temp: '14 °C',
          celestialVis: 0.66,
          celestialBlur: '3.5px',
          celestialContrast: 0.86,
          tint: 'linear-gradient(115deg, rgba(72, 92, 118, 0.34) 0%, rgba(22, 34, 52, 0.60) 65%, rgba(16, 26, 42, 0.64) 100%)',
          sunBreak: { opacity: 0.56, background: 'radial-gradient(ellipse 38% 54% at 14% 50%, rgba(242, 248, 255, 0.72) 0%, rgba(186, 212, 242, 0.24) 48%, transparent 78%)' },
          stormCloud: { opacity: 0.80, filter: 'saturate(0.35) brightness(0.70) contrast(1.16)', mask: 'linear-gradient(to right, rgba(0,0,0,0.26) 0%, rgba(0,0,0,0.98) 44%)', dur: '62s' },
          mist: { opacity: 0.26, filter: 'saturate(0.25) brightness(0.78)', dur: '132s' },
          rainFar: { opacity: 0.86, size: '460px 460px', transform: 'skewX(-12deg) scale(1.14)', mask: 'linear-gradient(to right, rgba(0,0,0,0.2) 0%, rgba(0,0,0,0.98) 45%)', dur: '1.95s', dy: 460, dx: -78 },
          rainNear: { opacity: 0.70, size: '720px 720px', transform: 'skewX(-12deg) scale(1.14)', mask: 'linear-gradient(to right, transparent 12%, rgba(0,0,0,0.95) 52%)', dur: '1.35s', dy: 720, dx: -120, x0: 140, y0: 90 },
        },
      ],
    },
    {
      index: 'Família 04',
      title: 'Chuvisco Gelado & Chuva Gelada',
      meta: '4 códigos · WMO 56, 57, 66, 67',
      gridClass: '',
      cards: [
        {
          code: 'WMO 56',
          label: 'Chuvisco gelado fraco',
          temp: '1 °C',
          celestialVis: 0.54,
          celestialBlur: '7.5px',
          celestialContrast: 0.74,
          tint: 'linear-gradient(to bottom, rgba(114, 140, 168, 0.46) 0%, rgba(154, 178, 202, 0.54) 100%)',
          stormCloud: { opacity: 0.48, filter: 'sepia(0.18) hue-rotate(175deg) saturate(1.20) brightness(1.02) contrast(0.88)', dur: '86s' },
          mist: { opacity: 0.32, filter: 'sepia(0.18) hue-rotate(175deg) saturate(1.25) brightness(1.04)', dur: '148s' },
          rainFar: { opacity: 0.24, size: '350px 350px', dur: '4.2s', dy: 350, dx: -16 },
        },
        {
          code: 'WMO 57',
          label: 'Chuvisco gelado denso',
          temp: '0 °C',
          celestialVis: 0.48,
          celestialBlur: '8.5px',
          celestialContrast: 0.72,
          tint: 'linear-gradient(to bottom, rgba(84, 110, 138, 0.54) 0%, rgba(124, 150, 176, 0.58) 100%)',
          stormCloud: { opacity: 0.64, filter: 'sepia(0.22) hue-rotate(178deg) saturate(1.25) brightness(0.90) contrast(0.96)', dur: '78s' },
          mist: { opacity: 0.40, filter: 'sepia(0.20) hue-rotate(178deg) saturate(1.25) brightness(0.94)', dur: '142s' },
          rainFar: { opacity: 0.42, size: '400px 400px', dur: '3.5s', dy: 400, dx: -22 },
        },
        {
          code: 'WMO 66',
          label: 'Chuva gelada fraca',
          temp: '0 °C',
          celestialVis: 0.50,
          celestialBlur: '8px',
          celestialContrast: 0.72,
          tint: 'linear-gradient(to bottom, rgba(72, 100, 132, 0.50) 0%, rgba(112, 140, 170, 0.54) 100%)',
          stormCloud: { opacity: 0.58, filter: 'sepia(0.24) hue-rotate(180deg) saturate(1.30) brightness(0.88) contrast(1.02)', dur: '74s' },
          rainFar: { opacity: 0.48, size: '440px 440px', transform: 'skewX(-6deg) scale(1.08)', dur: '3.1s', dy: 440, dx: -38 },
          rainNear: { opacity: 0.28, size: '660px 660px', transform: 'skewX(-6deg) scale(1.08)', dur: '2.15s', dy: 660, dx: -56, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 67',
          label: 'Chuva gelada forte',
          temp: '-1 °C',
          celestialVis: 0.42,
          celestialBlur: '9.5px',
          celestialContrast: 0.68,
          tint: 'linear-gradient(to bottom, rgba(36, 56, 82, 0.56) 0%, rgba(68, 94, 122, 0.56) 100%)',
          stormCloud: { opacity: 0.80, filter: 'sepia(0.26) hue-rotate(182deg) saturate(1.35) brightness(0.72) contrast(1.10)', dur: '66s' },
          mist: { opacity: 0.28, filter: 'sepia(0.22) hue-rotate(180deg) saturate(1.30) brightness(0.78)', dur: '138s' },
          rainFar: { opacity: 0.78, size: '470px 470px', transform: 'skewX(-10deg) scale(1.12)', dur: '2.25s', dy: 470, dx: -68 },
          rainNear: { opacity: 0.56, size: '720px 720px', transform: 'skewX(-10deg) scale(1.12)', dur: '1.58s', dy: 720, dx: -102, x0: 140, y0: 90 },
        },
      ],
    },
    {
      index: 'Família 05',
      title: 'Neve & Aguaceiros de Neve',
      meta: '6 códigos · WMO 71, 73, 75, 77, 85, 86',
      gridClass: 'cols-3',
      cards: [
        {
          code: 'WMO 71',
          label: 'Queda de neve fraca',
          temp: '0 °C',
          celestialVis: 0.58,
          celestialBlur: '7px',
          celestialContrast: 0.76,
          tint: 'linear-gradient(to bottom, rgba(132, 150, 170, 0.40) 0%, rgba(176, 190, 206, 0.48) 100%)',
          stormCloud: { opacity: 0.40, filter: 'saturate(0.18) brightness(1.10) contrast(0.84)', dur: '88s' },
          snowFar: { opacity: 0.48, size: '380px 380px', dur: '10.5s', dy: 380, sway: 22, dx: 0 },
        },
        {
          code: 'WMO 73',
          label: 'Queda de neve moderada',
          temp: '-1 °C',
          celestialVis: 0.54,
          celestialBlur: '8px',
          celestialContrast: 0.74,
          tint: 'linear-gradient(to bottom, rgba(142, 158, 176, 0.48) 0%, rgba(186, 198, 212, 0.56) 100%)',
          stormCloud: { opacity: 0.54, filter: 'saturate(0.14) brightness(1.06) contrast(0.88)', dur: '82s' },
          mist: { opacity: 0.22, filter: 'saturate(0.10) brightness(1.08)', dur: '150s' },
          snowFar: { opacity: 0.72, size: '420px 420px', dur: '9.2s', dy: 420, sway: 26, dx: -16 },
          snowNear: { opacity: 0.52, size: '760px 760px', dur: '6.8s', dy: 760, sway: 38, dx: -28, x0: 180, y0: 120 },
        },
        {
          code: 'WMO 75',
          label: 'Queda de neve forte',
          temp: '-3 °C',
          celestialVis: 0.46,
          celestialBlur: '9.5px',
          celestialContrast: 0.70,
          tint: 'linear-gradient(to bottom, rgba(152, 166, 182, 0.56) 0%, rgba(196, 208, 220, 0.64) 100%)',
          stormCloud: { opacity: 0.66, filter: 'saturate(0.10) brightness(1.04) contrast(0.82)', dur: '74s' },
          mist: { opacity: 0.34, filter: 'saturate(0.08) brightness(1.10)', dur: '142s' },
          snowFar: { opacity: 0.92, size: '460px 460px', dur: '7.4s', dy: 460, sway: 30, dx: -24 },
          snowNear: { opacity: 0.84, size: '820px 820px', dur: '5.2s', dy: 820, sway: 46, dx: -44, x0: 180, y0: 120 },
        },
        {
          code: 'WMO 77',
          label: 'Grãos de neve',
          temp: '-2 °C',
          celestialVis: 0.54,
          celestialBlur: '7.5px',
          celestialContrast: 0.74,
          tint: 'linear-gradient(to bottom, rgba(108, 118, 130, 0.48) 0%, rgba(144, 154, 166, 0.54) 100%)',
          stormCloud: { opacity: 0.50, filter: 'saturate(0.08) brightness(0.96) contrast(0.84)', dur: '84s' },
          snowFar: { opacity: 0.46, size: '300px 300px', useGrains: true, dur: '7.6s', dy: 300, sway: 10, dx: -14 },
          snowNear: { opacity: 0.24, size: '460px 460px', useGrains: true, dur: '5.8s', dy: 460, sway: 14, dx: -20, x0: 140, y0: 90 },
        },
        {
          code: 'WMO 85',
          label: 'Aguaceiros de neve fracos',
          temp: '0 °C',
          celestialVis: 0.78,
          celestialBlur: '2px',
          celestialContrast: 0.92,
          tint: 'linear-gradient(125deg, rgba(96, 128, 164, 0.24) 0%, rgba(136, 152, 172, 0.48) 100%)',
          sunBreak: { opacity: 0.48, background: 'radial-gradient(ellipse 46% 56% at 20% 38%, rgba(242, 248, 255, 0.68) 0%, rgba(205, 224, 245, 0.25) 48%, transparent 78%)' },
          cumulus: { opacity: 0.44, filter: 'saturate(0.45) brightness(1.02)', dur: '118s' },
          stormCloud: { opacity: 0.50, filter: 'saturate(0.20) brightness(0.96) contrast(0.96)', mask: 'linear-gradient(to right, transparent 5%, rgba(0,0,0,0.95) 48%)', dur: '78s' },
          snowFar: { opacity: 0.52, size: '380px 380px', mask: 'linear-gradient(to right, rgba(0,0,0,0.2) 0%, rgba(0,0,0,0.92) 55%)', dur: '8.4s', dy: 380, sway: 24, dx: -20 },
        },
        {
          code: 'WMO 86',
          label: 'Aguaceiros de neve fortes',
          temp: '-2 °C',
          celestialVis: 0.66,
          celestialBlur: '3.5px',
          celestialContrast: 0.86,
          tint: 'linear-gradient(120deg, rgba(98, 116, 138, 0.34) 0%, rgba(44, 58, 76, 0.60) 100%)',
          sunBreak: { opacity: 0.44, background: 'radial-gradient(ellipse 40% 50% at 16% 44%, rgba(238, 246, 255, 0.68) 0%, rgba(190, 212, 236, 0.22) 48%, transparent 78%)' },
          stormCloud: { opacity: 0.76, filter: 'saturate(0.22) brightness(0.78) contrast(1.16)', mask: 'linear-gradient(to right, rgba(0,0,0,0.24) 0%, rgba(0,0,0,0.98) 45%)', dur: '68s' },
          mist: { opacity: 0.22, filter: 'saturate(0.15) brightness(0.90)', dur: '140s' },
          snowFar: { opacity: 0.88, size: '440px 440px', transform: 'skewX(-12deg) scale(1.14)', dur: '6.2s', dy: 440, sway: 28, dx: -48 },
          snowNear: { opacity: 0.74, size: '780px 780px', transform: 'skewX(-12deg) scale(1.14)', dur: '4.4s', dy: 780, sway: 42, dx: -84, x0: 180, y0: 120 },
        },
      ],
    },
    {
      index: 'Família 06',
      title: 'Trovoada & Granizo',
      meta: '3 códigos · WMO 95, 96, 99',
      gridClass: 'cols-3',
      cards: [
        {
          code: 'WMO 95',
          label: 'Trovoada fraca / moderada',
          temp: '16 °C',
          celestialVis: 0.40,
          celestialBlur: '10.5px',
          celestialContrast: 0.64,
          tint: 'linear-gradient(to bottom, rgba(18, 26, 48, 0.56) 0%, rgba(36, 50, 80, 0.54) 100%)',
          stormCloud: { opacity: 0.84, filter: 'sepia(0.18) hue-rotate(195deg) saturate(1.25) brightness(0.66) contrast(1.16)', dur: '68s' },
          lightningGlow: {
            opacity: 0.74,
            background: 'radial-gradient(circle closest-side at 50% 28%, rgba(196, 224, 255, 0.56) 0%, rgba(132, 178, 250, 0.22) 45%, transparent 72%)',
            colorA: 'rgba(198, 226, 255, 0.68)',
            colorB: 'rgba(132, 178, 250, 0.26)',
          },
          lightningFork: { opacity: 0.94, transform: 'translateX(-2%) translateY(-2%) scale(1.18)', minGap: 4200, maxGap: 8800 },
          rainFar: { opacity: 0.52, size: '460px 460px', transform: 'skewX(-9deg) scale(1.10)', dur: '2.3s', dy: 460, dx: -58 },
        },
        {
          code: 'WMO 96',
          label: 'Trovoada com granizo fraco',
          temp: '14 °C',
          celestialVis: 0.38,
          celestialBlur: '11px',
          celestialContrast: 0.64,
          tint: 'linear-gradient(to bottom, rgba(16, 36, 44, 0.58) 0%, rgba(32, 60, 66, 0.56) 100%)',
          stormCloud: { opacity: 0.86, filter: 'sepia(0.24) hue-rotate(148deg) saturate(1.20) brightness(0.60) contrast(1.18)', dur: '64s' },
          lightningGlow: {
            opacity: 0.68,
            background: 'radial-gradient(circle closest-side at 42% 30%, rgba(186, 234, 248, 0.52) 0%, rgba(114, 184, 212, 0.20) 46%, transparent 72%)',
            colorA: 'rgba(190, 236, 250, 0.64)',
            colorB: 'rgba(114, 186, 214, 0.24)',
          },
          lightningFork: { opacity: 0.86, transform: 'translateX(-10%) translateY(1%) scale(1.12)', minGap: 4500, maxGap: 9000 },
          rainFar: { opacity: 0.44, size: '460px 460px', transform: 'skewX(-10deg) scale(1.12)', dur: '2.4s', dy: 460, dx: -64 },
          hailFar: { opacity: 0.60, size: '360px 360px', transform: 'skewX(-11deg) scale(1.12)', dur: '1.35s', dy: 360, dx: -68 },
          hailNear: { opacity: 0.46, size: '520px 520px', transform: 'skewX(-11deg) scale(1.12)', dur: '0.98s', dy: 520, dx: -96, x0: 130, y0: 80 },
        },
        {
          code: 'WMO 99',
          label: 'Trovoada com granizo forte',
          temp: '12 °C',
          celestialVis: 0.36,
          celestialBlur: '11.5px',
          celestialContrast: 0.62,
          tint: 'linear-gradient(to bottom, rgba(12, 30, 38, 0.62) 0%, rgba(24, 52, 60, 0.60) 100%)',
          stormCloud: { opacity: 0.88, filter: 'sepia(0.28) hue-rotate(154deg) saturate(1.28) brightness(0.54) contrast(1.24)', dur: '60s' },
          lightningGlow: {
            opacity: 0.78,
            background: 'radial-gradient(circle closest-side at 57% 28%, rgba(202, 240, 255, 0.60) 0%, rgba(120, 196, 238, 0.24) 45%, transparent 72%)',
            colorA: 'rgba(206, 242, 255, 0.72)',
            colorB: 'rgba(120, 198, 240, 0.28)',
          },
          lightningFork: { opacity: 0.96, transform: 'translateX(7%) translateY(-1%) scaleX(-1) scale(1.16)', minGap: 3800, maxGap: 8200 },
          mist: { opacity: 0.18, filter: 'saturate(0.30) brightness(0.68)', dur: '132s' },
          rainFar: { opacity: 0.56, size: '480px 480px', transform: 'skewX(-13deg) scale(1.14)', dur: '2.05s', dy: 480, dx: -82 },
          hailFar: { opacity: 0.78, size: '360px 360px', transform: 'skewX(-14deg) scale(1.16)', dur: '1.10s', dy: 360, dx: -86 },
          hailNear: { opacity: 0.66, size: '520px 520px', transform: 'skewX(-14deg) scale(1.16)', dur: '0.80s', dy: 520, dx: -124, x0: 150, y0: 95 },
        },
      ],
    },
  ];

  /* =====================================================================
     CATÁLOGO 2: PROPOSTA RECOMENDADA (10 CLIMAS FINAIS CONSOLIDADOS)
     ===================================================================== */
  const WMO_10_RECOMMENDED = [
    {
      code: '01 · Céu Limpo',
      label: 'Céu Limpo',
      desc: 'Céu puro nas 10 fases solares/lunares, com Sol ou Lua 100% visíveis e respiração atmosférica subtil.',
      wmoCodes: ['WMO 0'],
      temp: '22 °C',
      clearBreathe: true,
      celestialVis: 1.0,
      tint: 'linear-gradient(to bottom, rgba(14, 74, 158, 0.06) 0%, rgba(186, 224, 255, 0.12) 100%)',
    },
    {
      code: '02 · Parcialmente Nublado',
      label: 'Parcialmente Nublado',
      desc: 'Nuvens altas em esteira contínua a deslizar e ocluir naturalmente o Sol ou a Lua.',
      wmoCodes: ['WMO 1', 'WMO 2'],
      temp: '20 °C',
      clearBreathe: true,
      celestialVis: 0.92,
      tint: 'linear-gradient(to bottom, rgba(18, 72, 148, 0.06) 0%, rgba(200, 226, 250, 0.15) 100%)',
      cumulus: { opacity: 0.98, paneBOpacity: 0.68, filter: 'brightness(1.02) contrast(1.12)', transform: 'scale(1.04)', dur: '122s' },
    },
    {
      code: '03 · Encoberto',
      label: 'Encoberto',
      desc: 'Cobertura contínua em tons neutros sem precipitação, ocluindo naturalmente o disco solar/lunar.',
      wmoCodes: ['WMO 3'],
      temp: '18 °C',
      celestialVis: 0.62,
      celestialBlur: '6px',
      celestialContrast: 0.78,
      tint: 'linear-gradient(to bottom, rgba(118, 130, 144, 0.44) 0%, rgba(176, 186, 198, 0.50) 100%)',
      cumulus: { opacity: 0.38, filter: 'saturate(0.18) brightness(0.94)', dur: '126s' },
      stormCloud: { opacity: 0.58, filter: 'saturate(0.12) brightness(1.12) contrast(0.86)', dur: '88s' },
    },
    {
      code: '04 · Nevoeiro',
      label: 'Nevoeiro',
      desc: 'Véu de neblina denso e difuso em deslocamento contínuo muito lento, cobrindo nevoeiro e sincelo.',
      wmoCodes: ['WMO 45', 'WMO 48'],
      temp: '13 °C',
      celestialVis: 0.56,
      celestialBlur: '9px',
      celestialContrast: 0.72,
      tint: 'linear-gradient(to bottom, rgba(172, 182, 194, 0.52) 0%, rgba(206, 214, 222, 0.64) 62%, rgba(218, 224, 230, 0.72) 100%)',
      stormCloud: { opacity: 0.24, filter: 'saturate(0.05) brightness(1.20) contrast(0.72)', dur: '90s' },
      mist: { opacity: 0.88, filter: 'saturate(0.08) brightness(1.12) contrast(0.82)', dur: '150s' },
    },
    {
      code: '05 · Chuvisco / Chuva Fraca',
      label: 'Chuvisco / Chuva Fraca',
      desc: 'Céu cinzento-azulado com neblina leve e cortinas de chuva finas em queda calma.',
      wmoCodes: ['WMO 51', 'WMO 53', 'WMO 55', 'WMO 56', 'WMO 57', 'WMO 61', 'WMO 66'],
      temp: '15 °C',
      celestialVis: 0.52,
      celestialBlur: '7.5px',
      celestialContrast: 0.74,
      tint: 'linear-gradient(to bottom, rgba(68, 84, 104, 0.48) 0%, rgba(110, 126, 146, 0.52) 100%)',
      stormCloud: { opacity: 0.58, filter: 'saturate(0.26) brightness(0.90) contrast(0.96)', dur: '78s' },
      mist: { opacity: 0.26, filter: 'saturate(0.20) brightness(0.94)', dur: '144s' },
      rainFar: { opacity: 0.42, size: '420px 420px', transform: 'skewX(-5deg) scale(1.08)', dur: '3.3s', dy: 420, dx: -30 },
      rainNear: { opacity: 0.22, size: '640px 640px', transform: 'skewX(-5deg) scale(1.08)', dur: '2.25s', dy: 640, dx: -46, x0: 140, y0: 90 },
    },
    {
      code: '06 · Chuva Forte',
      label: 'Chuva Forte',
      desc: 'Nuvens carregadas em deslocamento contínuo e duas camadas de precipitação inclinada.',
      wmoCodes: ['WMO 63', 'WMO 65', 'WMO 67'],
      temp: '13 °C',
      celestialVis: 0.44,
      celestialBlur: '9px',
      celestialContrast: 0.68,
      tint: 'linear-gradient(to bottom, rgba(34, 46, 64, 0.52) 0%, rgba(64, 78, 98, 0.54) 100%)',
      stormCloud: { opacity: 0.80, filter: 'saturate(0.30) brightness(0.72) contrast(1.10)', dur: '66s' },
      mist: { opacity: 0.28, filter: 'saturate(0.24) brightness(0.78)', dur: '136s' },
      rainFar: { opacity: 0.74, size: '470px 470px', transform: 'skewX(-10deg) scale(1.12)', dur: '2.2s', dy: 470, dx: -64 },
      rainNear: { opacity: 0.58, size: '720px 720px', transform: 'skewX(-10deg) scale(1.12)', dur: '1.52s', dy: 720, dx: -96, x0: 140, y0: 90 },
    },
    {
      code: '07 · Aguaceiros',
      label: 'Aguaceiros',
      desc: 'Contraste entre a aberta luminosa à esquerda e a cortina de nuvens e chuva à direita.',
      wmoCodes: ['WMO 80', 'WMO 81', 'WMO 82'],
      temp: '16 °C',
      celestialVis: 0.76,
      celestialBlur: '2px',
      celestialContrast: 0.92,
      tint: 'linear-gradient(120deg, rgba(60, 86, 118, 0.30) 0%, rgba(32, 44, 62, 0.56) 100%)',
      sunBreak: { opacity: 0.48, background: 'radial-gradient(ellipse 44% 54% at 18% 42%, rgba(242, 248, 255, 0.66) 0%, rgba(186, 212, 242, 0.24) 48%, transparent 78%)' },
      cumulus: { opacity: 0.38, filter: 'brightness(0.98) contrast(1.06)', transform: 'scale(1.06)', dur: '116s' },
      stormCloud: { opacity: 0.74, filter: 'saturate(0.32) brightness(0.80) contrast(1.14)', mask: 'linear-gradient(to right, rgba(0,0,0,0.18) 0%, rgba(0,0,0,0.96) 46%)', dur: '70s' },
      rainFar: { opacity: 0.68, size: '460px 460px', transform: 'skewX(-9deg) scale(1.10)', mask: 'linear-gradient(to right, rgba(0,0,0,0.18) 0%, rgba(0,0,0,0.92) 50%, rgba(0,0,0,0.96) 100%)', dur: '2.35s', dy: 460, dx: -58 },
      rainNear: { opacity: 0.44, size: '680px 680px', transform: 'skewX(-9deg) scale(1.10)', mask: 'linear-gradient(to right, transparent 15%, rgba(0,0,0,0.92) 58%)', dur: '1.62s', dy: 680, dx: -86, x0: 140, y0: 90 },
    },
    {
      code: '08 · Neve',
      label: 'Neve',
      desc: 'Atmosfera invernal suave com flocos em duas profundidades, cobrindo neve contínua e aguaceiros de neve.',
      wmoCodes: ['WMO 71', 'WMO 73', 'WMO 75', 'WMO 77', 'WMO 85', 'WMO 86'],
      temp: '-1 °C',
      celestialVis: 0.54,
      celestialBlur: '8px',
      celestialContrast: 0.74,
      tint: 'linear-gradient(to bottom, rgba(142, 158, 176, 0.48) 0%, rgba(186, 198, 212, 0.56) 100%)',
      stormCloud: { opacity: 0.56, filter: 'saturate(0.14) brightness(1.06) contrast(0.86)', dur: '84s' },
      mist: { opacity: 0.24, filter: 'saturate(0.10) brightness(1.08)', dur: '148s' },
      snowFar: { opacity: 0.76, size: '420px 420px', dur: '9.0s', dy: 420, sway: 26, dx: -16 },
      snowNear: { opacity: 0.58, size: '760px 760px', dur: '6.4s', dy: 760, sway: 38, dx: -28, x0: 180, y0: 120 },
    },
    {
      code: '09 · Trovoada',
      label: 'Trovoada',
      desc: 'Nuvens de tempestade profundas, brilho elétrico interno, relâmpago distante e chuva moderada/forte.',
      wmoCodes: ['WMO 95'],
      temp: '15 °C',
      celestialVis: 0.40,
      celestialBlur: '10.5px',
      celestialContrast: 0.64,
      tint: 'linear-gradient(to bottom, rgba(18, 26, 48, 0.56) 0%, rgba(36, 50, 80, 0.54) 100%)',
      stormCloud: { opacity: 0.84, filter: 'sepia(0.18) hue-rotate(195deg) saturate(1.25) brightness(0.66) contrast(1.16)', dur: '68s' },
      lightningGlow: {
        opacity: 0.74,
        background: 'radial-gradient(circle closest-side at 50% 28%, rgba(196, 224, 255, 0.56) 0%, rgba(132, 178, 250, 0.22) 45%, transparent 72%)',
        colorA: 'rgba(198, 226, 255, 0.68)',
        colorB: 'rgba(132, 178, 250, 0.26)',
      },
      lightningFork: { opacity: 0.94, transform: 'translateX(-2%) translateY(-2%) scale(1.18)', minGap: 4200, maxGap: 8800 },
      mist: { opacity: 0.16, filter: 'saturate(0.28) brightness(0.70)', dur: '136s' },
      rainFar: { opacity: 0.60, size: '460px 460px', transform: 'skewX(-10deg) scale(1.12)', dur: '2.25s', dy: 460, dx: -64 },
      rainNear: { opacity: 0.42, size: '700px 700px', transform: 'skewX(-10deg) scale(1.12)', dur: '1.55s', dy: 700, dx: -96, x0: 140, y0: 90 },
    },
    {
      code: '10 · Trovoada com Granizo',
      label: 'Trovoada com Granizo',
      desc: 'Tempestade severa em tom azul-petróleo, relâmpago frequente, chuva de fundo e grãos de granizo.',
      wmoCodes: ['WMO 96', 'WMO 99'],
      temp: '12 °C',
      celestialVis: 0.36,
      celestialBlur: '11.5px',
      celestialContrast: 0.62,
      tint: 'linear-gradient(to bottom, rgba(12, 30, 38, 0.60) 0%, rgba(24, 52, 60, 0.58) 100%)',
      stormCloud: { opacity: 0.88, filter: 'sepia(0.26) hue-rotate(152deg) saturate(1.26) brightness(0.56) contrast(1.22)', dur: '62s' },
      lightningGlow: {
        opacity: 0.78,
        background: 'radial-gradient(circle closest-side at 57% 28%, rgba(202, 240, 255, 0.60) 0%, rgba(120, 196, 238, 0.24) 45%, transparent 72%)',
        colorA: 'rgba(206, 242, 255, 0.72)',
        colorB: 'rgba(120, 198, 240, 0.28)',
      },
      lightningFork: { opacity: 0.95, transform: 'translateX(7%) translateY(-1%) scaleX(-1) scale(1.16)', minGap: 3900, maxGap: 8400 },
      mist: { opacity: 0.18, filter: 'saturate(0.30) brightness(0.68)', dur: '132s' },
      rainFar: { opacity: 0.52, size: '480px 480px', transform: 'skewX(-13deg) scale(1.14)', dur: '2.1s', dy: 480, dx: -80 },
      hailFar: { opacity: 0.74, size: '360px 360px', transform: 'skewX(-14deg) scale(1.16)', dur: '1.14s', dy: 360, dx: -84 },
      hailNear: { opacity: 0.60, size: '520px 520px', transform: 'skewX(-14deg) scale(1.16)', dur: '0.84s', dy: 520, dx: -120, x0: 150, y0: 95 },
    },
  ];

  /* =====================================================================
     ESTADO GLOBAL & CONSTRUTOR DE MOLDURAS 16:9
     ===================================================================== */
  const state = {
    phaseId: 'meio_dia',
    motion: 'animated', // 'static' | 'animated'
    transparentAstro: 'sun', // 'sun' | 'moon' (usado na fase Transparente)
    showTvClock: false,
    modalIndex: -1,
    flatCards: [],
  };

  /* =====================================================================
     OCLUSÃO CLIMÁTICA AUTOMÁTICA + MOTOR LEVE DE ESTRELAS / ESTRELAS CADENTES
     - Estrelas & estrelas cadentes: apenas WMO 0, 1 (total) e WMO 2 (parcial);
       suprimidas (0) em Encoberto, Nevoeiro, Chuva, Neve e Trovoada.
     - Loop rAF único: para a 0% CPU em Estático ou fases diurnas;
       pausa a grelha quando o modal 16:9 está aberto.
     ===================================================================== */
  function resolveCardFxProfile(card) {
    const code = card.code || '';
    const isClear0 = code === 'WMO 0' || code.startsWith('01 ·');
    const isMainlyClear1 = code === 'WMO 1';
    const isPartlyCloudy2 = code === 'WMO 2' || code.startsWith('02 ·');
    const isShower = Boolean(card.sunBreak);

    let starVis = 0;
    if (isClear0) starVis = 1.0;
    else if (isMainlyClear1) starVis = 0.92;
    else if (isPartlyCloudy2) starVis = 0.78;

    let raysVis = 0;
    if (isClear0) raysVis = 0.88;
    else if (isMainlyClear1) raysVis = 0.96;
    else if (isPartlyCloudy2) raysVis = 0.92;
    else if (isShower) raysVis = 0.82;

    let coronaVis = 0.28;
    if (isClear0) coronaVis = 0.98;
    else if (isMainlyClear1) coronaVis = 0.94;
    else if (isPartlyCloudy2) coronaVis = 0.88;
    else if (isShower) coronaVis = 0.72;
    else if (card.lightningFork || card.hailFar) coronaVis = 0.22;
    else if (card.rainFar || card.snowFar) coronaVis = 0.28;
    else coronaVis = 0.34;

    let horizonVis = 0.22;
    if (isClear0 || isMainlyClear1) horizonVis = 1.0;
    else if (isPartlyCloudy2) horizonVis = 0.86;
    else if (isShower) horizonVis = 0.62;
    else if (!card.rainFar && !card.snowFar && !card.hailFar) horizonVis = 0.36;

    return { starVis, raysVis, coronaVis, horizonVis };
  }

  const starCanvases = new Map(); // canvas -> entry
  let modalStarCanvas = null;
  let starRafId = 0;
  let lastGridDrawMs = 0;

  function createStarField(count, seed) {
    const rnd = mulberry32(seed);
    const stars = [];
    for (let i = 0; i < count; i++) {
      const colorRoll = rnd();
      let tint = '#f8fafc'; // branco-neutro (~52%)
      if (colorRoll < 0.30) tint = '#d8e8ff'; // branco-azulado (~30%)
      else if (colorRoll > 0.82) tint = '#fff0d6'; // leve branco-âmbar (~18%)

      stars.push({
        x: 0.03 + rnd() * 0.94,
        y: 0.03 + Math.pow(rnd(), 1.22) * 0.60,
        r: 0.80 + Math.pow(rnd(), 1.55) * 1.20, // 0.8 px a 2.0 px
        baseAlpha: 0.36 + rnd() * 0.56,
        speed: 0.95 + rnd() * 1.65,
        depth: 0.36 + rnd() * 0.24,
        phase: rnd() * Math.PI * 2,
        tint,
      });
    }
    return stars;
  }

  function spawnShootingStar(entry, nowMs) {
    const fromLeft = Math.random() > 0.45;
    const startX = fromLeft ? (0.08 + Math.random() * 0.48) : (0.44 + Math.random() * 0.48);
    const startY = 0.04 + Math.random() * 0.26;
    const angleDeg = fromLeft ? (18 + Math.random() * 22) : (140 + Math.random() * 22);
    const angleRad = (angleDeg * Math.PI) / 180;
    const dist = 0.20 + Math.random() * 0.20;
    const durMs = 700 + Math.random() * 400; // 0.7s a 1.1s

    entry.meteors.push({
      x0: startX,
      y0: startY,
      dx: Math.cos(angleRad) * dist,
      dy: Math.sin(angleRad) * dist * 1.32,
      tailFrac: 0.34 + Math.random() * 0.18,
      startMs: nowMs,
      durMs,
      peakAlpha: 0.84 + Math.random() * 0.16,
    });
  }

  function registerStarCanvas(canvas, starVis, isModal, seed) {
    const entry = {
      canvas,
      ctx: canvas.getContext('2d'),
      starVis,
      isModal,
      stars: createStarField(65, seed),
      meteors: [],
      nextMeteorAt: performance.now() + (isModal ? 2000 : 2600) + Math.random() * 4200,
    };
    starCanvases.set(canvas, entry);
    if (isModal) modalStarCanvas = canvas;
    syncStarEngine();
    return entry;
  }

  function clearStarCanvas(entry) {
    entry.ctx.clearRect(0, 0, entry.canvas.width, entry.canvas.height);
    entry.meteors.length = 0;
  }

  function drawStarEntry(entry, phase, nowMs, isStaticFrame = false) {
    const ctx = entry.ctx;
    const W = entry.canvas.width;
    const H = entry.canvas.height;
    ctx.clearRect(0, 0, W, H);

    const effectiveVis = entry.starVis * (phase.starMult || 0);
    if (effectiveVis <= 0.01) return;

    const maxStars = Math.min(entry.stars.length, phase.starCount || 60);
    const tSec = nowMs * 0.001;
    const scaleR = entry.isModal ? 1.0 : 0.66;

    // 1. Campo estelar orgânico com temperaturas de cor e cintilação suave dessincronizada
    for (let i = 0; i < maxStars; i++) {
      const s = entry.stars[i];
      const twinkle = isStaticFrame
        ? 0.86
        : (1 - s.depth * 0.5) + (s.depth * 0.5) * Math.sin(tSec * s.speed + s.phase);
      const alpha = s.baseAlpha * twinkle * effectiveVis;
      if (alpha <= 0.02) continue;

      const cx = s.x * W;
      const cy = s.y * H;
      const rad = s.r * scaleR;

      // Micro-halo subtil nas estrelas mais brilhantes
      if (s.r >= 1.52) {
        ctx.globalAlpha = alpha * 0.24;
        ctx.fillStyle = s.tint;
        ctx.beginPath();
        ctx.arc(cx, cy, rad * 2.15, 0, Math.PI * 2);
        ctx.fill();
      }

      ctx.globalAlpha = alpha;
      ctx.fillStyle = s.tint;
      ctx.beginPath();
      ctx.arc(cx, cy, rad, 0, Math.PI * 2);
      ctx.fill();
    }

    if (isStaticFrame) {
      ctx.globalAlpha = 1;
      return;
    }

    // 2. Estrelas cadentes esporádicas em locais aleatórios (5–11s)
    if (phase.allowShootingStars && nowMs >= entry.nextMeteorAt) {
      spawnShootingStar(entry, nowMs);
      entry.nextMeteorAt = nowMs + 5000 + Math.random() * 6000;
    }

    if (entry.meteors.length) {
      const kept = [];
      for (let i = 0; i < entry.meteors.length; i++) {
        const m = entry.meteors[i];
        const u = (nowMs - m.startMs) / m.durMs;
        if (u >= 1) continue;
        kept.push(m);

        const headU = Math.min(1, u);
        const tailU = Math.max(0, headU - m.tailFrac);
        const fade = u < 0.16 ? u / 0.16 : (1 - u) / 0.84;
        const alpha = Math.max(0, fade) * m.peakAlpha * Math.min(1, effectiveVis * 1.18);

        const hx = (m.x0 + m.dx * headU) * W;
        const hy = (m.y0 + m.dy * headU) * H;
        const tx = (m.x0 + m.dx * tailU) * W;
        const ty = (m.y0 + m.dy * tailU) * H;

        const grad = ctx.createLinearGradient(tx, ty, hx, hy);
        grad.addColorStop(0, 'rgba(214, 234, 255, 0)');
        grad.addColorStop(0.55, `rgba(226, 240, 255, ${(alpha * 0.42).toFixed(3)})`);
        grad.addColorStop(0.88, `rgba(244, 250, 255, ${(alpha * 0.86).toFixed(3)})`);
        grad.addColorStop(1, `rgba(255, 255, 255, ${alpha.toFixed(3)})`);

        ctx.save();
        ctx.globalAlpha = 1;
        ctx.strokeStyle = grad;
        ctx.lineWidth = entry.isModal ? 1.65 : 1.10;
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(tx, ty);
        ctx.lineTo(hx, hy);
        ctx.stroke();

        // Halo ténue + núcleo branco-prateado nítido na ponta
        ctx.fillStyle = `rgba(224, 240, 255, ${(alpha * 0.35).toFixed(3)})`;
        ctx.beginPath();
        ctx.arc(hx, hy, entry.isModal ? 3.4 : 2.1, 0, Math.PI * 2);
        ctx.fill();

        ctx.fillStyle = `rgba(255, 255, 255, ${alpha.toFixed(3)})`;
        ctx.beginPath();
        ctx.arc(hx, hy, entry.isModal ? 1.55 : 1.05, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }
      entry.meteors = kept;
    }
    ctx.globalAlpha = 1;
  }

  function starLoop(nowMs) {
    const phase = getPhaseById(state.phaseId);
    if (state.motion !== 'animated' || (phase.starMult || 0) <= 0.01) {
      starRafId = 0;
      return;
    }

    const modalOpen = state.modalIndex >= 0;
    if (modalOpen) {
      if (modalStarCanvas && starCanvases.has(modalStarCanvas)) {
        drawStarEntry(starCanvases.get(modalStarCanvas), phase, nowMs, false);
      }
    } else {
      // Na grelha, desenhar a ~25 fps para manter CPU ultra-leve com os 28 cartões
      if (nowMs - lastGridDrawMs >= 38) {
        lastGridDrawMs = nowMs;
        for (const [canvas, entry] of starCanvases.entries()) {
          if (!canvas.isConnected) {
            starCanvases.delete(canvas);
            continue;
          }
          if (!entry.isModal) {
            drawStarEntry(entry, phase, nowMs, false);
          }
        }
      }
    }

    starRafId = window.requestAnimationFrame(starLoop);
  }

  function syncStarEngine() {
    const phase = getPhaseById(state.phaseId);
    const hasStars = (phase.starMult || 0) > 0.01 && starCanvases.size > 0;
    const shouldAnimate = state.motion === 'animated' && hasStars;

    if (!shouldAnimate) {
      if (starRafId) {
        window.cancelAnimationFrame(starRafId);
        starRafId = 0;
      }
      for (const [canvas, entry] of starCanvases.entries()) {
        if (!canvas.isConnected) {
          starCanvases.delete(canvas);
          continue;
        }
        entry.meteors.length = 0;
        if (hasStars) {
          // Modo Estático: desenhar 1 único frame estático bem composto (0% CPU)
          drawStarEntry(entry, phase, 0, true);
        } else {
          clearStarCanvas(entry);
        }
      }
      return;
    }

    if (!starRafId) {
      lastGridDrawMs = 0;
      starRafId = window.requestAnimationFrame(starLoop);
    }
  }

  function triggerModalShootingStar() {
    if (!modalStarCanvas || !starCanvases.has(modalStarCanvas)) return;
    const phase = getPhaseById(state.phaseId);
    if (state.motion !== 'animated' || !phase.allowShootingStars) return;
    const entry = starCanvases.get(modalStarCanvas);
    if (entry.starVis <= 0.01) return;
    spawnShootingStar(entry, performance.now());
    syncStarEngine();
  }

  /* =====================================================================
     MOTOR LEVE DE DESCARGAS ELÉTRICAS REALISTAS (MODO ANIMADO)
     - Clarão instantâneo multi-pulso (~50ms pico -> ~80ms quebra -> ~70ms 2.º pico -> ~300ms decaimento)
     - Imprevisibilidade natural: intervalos 4–9s dessincronizados, variação de
       posição horizontal, espelhamento scaleX(1/-1), escala 0.95–1.18 e sheet lightning ocasional.
     - Em modo Estático: cancela timers e restaura relâmpago grande e bem composto.
     ===================================================================== */
  const lightningEntries = new Map(); // frame -> entry

  function clearEntryTimers(entry) {
    entry.timers.forEach((id) => window.clearTimeout(id));
    entry.timers.length = 0;
  }

  function scheduleTimer(entry, fn, ms) {
    const id = window.setTimeout(() => {
      const idx = entry.timers.indexOf(id);
      if (idx >= 0) entry.timers.splice(idx, 1);
      fn();
    }, ms);
    entry.timers.push(id);
    return id;
  }

  function restoreLightningStatic(entry) {
    clearEntryTimers(entry);
    const { glowEl, forkEl, sheetEl, staticGlowBg, staticGlowOp, staticForkOp, staticForkTransform } = entry;
    if (sheetEl) {
      sheetEl.style.transition = 'none';
      sheetEl.style.opacity = '0';
    }
    if (glowEl) {
      glowEl.style.transition = 'none';
      glowEl.style.background = staticGlowBg;
      glowEl.style.opacity = String(staticGlowOp);
    }
    if (forkEl) {
      forkEl.style.transition = 'none';
      forkEl.style.transform = staticForkTransform;
      forkEl.style.filter = 'brightness(1.08) contrast(1.06)';
      forkEl.style.opacity = String(staticForkOp);
    }
  }

  function setLightningIdle(entry) {
    const { glowEl, forkEl, sheetEl } = entry;
    if (sheetEl) {
      sheetEl.style.transition = 'none';
      sheetEl.style.opacity = '0';
    }
    if (glowEl) {
      glowEl.style.transition = 'none';
      glowEl.style.opacity = '0.07';
    }
    if (forkEl) {
      forkEl.style.transition = 'none';
      forkEl.style.opacity = '0';
    }
  }

  function triggerLightningDischarge(entry) {
    if (!entry.frame.isConnected) {
      clearEntryTimers(entry);
      lightningEntries.delete(entry.frame);
      return;
    }
    if (state.motion !== 'animated') return;
    if (state.modalIndex >= 0 && !entry.isModal) return;

    const { glowEl, forkEl, sheetEl, colorA, colorB } = entry;
    const isSheetOnly = Math.random() < 0.28; // ~28% clarão interno difuso sem raio visível

    if (isSheetOnly) {
      const gx = (24 + Math.random() * 52).toFixed(1);
      const gy = (20 + Math.random() * 18).toFixed(1);
      if (glowEl) {
        glowEl.style.background = `radial-gradient(circle closest-side at ${gx}% ${gy}%, ${colorA} 0%, ${colorB} 46%, transparent 74%)`;
        glowEl.style.transition = 'opacity 55ms ease-out';
        glowEl.style.opacity = '0.78';
      }
      if (sheetEl) {
        sheetEl.style.transition = 'opacity 55ms ease-out';
        sheetEl.style.opacity = '0.24';
      }

      scheduleTimer(entry, () => {
        if (glowEl) {
          glowEl.style.transition = 'opacity 65ms linear';
          glowEl.style.opacity = '0.26';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 65ms linear';
          sheetEl.style.opacity = '0.06';
        }
      }, 65);

      scheduleTimer(entry, () => {
        if (glowEl) {
          glowEl.style.transition = 'opacity 50ms ease-out';
          glowEl.style.opacity = '0.62';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 50ms ease-out';
          sheetEl.style.opacity = '0.18';
        }
      }, 140);

      scheduleTimer(entry, () => {
        if (glowEl) {
          glowEl.style.transition = 'opacity 340ms ease-out';
          glowEl.style.opacity = '0.07';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 320ms ease-out';
          sheetEl.style.opacity = '0';
        }
      }, 205);
    } else {
      // Descarga completa com raio: posição horizontal, espelhamento e escala aleatórios
      const tx = Math.round(-16 + Math.random() * 32);
      const ty = Math.round(-4 + Math.random() * 6);
      const flip = Math.random() < 0.5 ? -1 : 1;
      const scale = (0.95 + Math.random() * 0.23).toFixed(2);
      const glowX = Math.max(18, Math.min(82, 50 + tx * 0.9)).toFixed(1);
      const glowY = (24 + Math.random() * 10).toFixed(1);

      if (forkEl) {
        forkEl.style.transition = 'none';
        forkEl.style.transform = `translateX(${tx}%) translateY(${ty}%) scaleX(${flip}) scale(${scale})`;
        forkEl.style.filter = 'brightness(1.12) contrast(1.08)';
      }
      if (glowEl) {
        glowEl.style.background = `radial-gradient(circle closest-side at ${glowX}% ${glowY}%, ${colorA} 0%, ${colorB} 46%, transparent 74%)`;
      }

      // Pico 1 (~50 ms): raio + clarão amplo das nuvens
      scheduleTimer(entry, () => {
        if (forkEl) {
          forkEl.style.transition = 'opacity 45ms ease-out';
          forkEl.style.opacity = '0.92';
        }
        if (glowEl) {
          glowEl.style.transition = 'opacity 45ms ease-out';
          glowEl.style.opacity = '0.90';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 45ms ease-out';
          sheetEl.style.opacity = '0.32';
        }
      }, 10);

      // Quebra rápida (~80 ms)
      scheduleTimer(entry, () => {
        if (forkEl) {
          forkEl.style.transition = 'opacity 60ms linear';
          forkEl.style.opacity = '0.12';
        }
        if (glowEl) {
          glowEl.style.transition = 'opacity 60ms linear';
          glowEl.style.opacity = '0.28';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 60ms linear';
          sheetEl.style.opacity = '0.07';
        }
      }, 65);

      // Segundo pico curto mais intenso (~70 ms)
      scheduleTimer(entry, () => {
        if (forkEl) {
          forkEl.style.transition = 'opacity 40ms ease-out';
          forkEl.style.filter = 'brightness(1.26) contrast(1.12)';
          forkEl.style.opacity = '1';
        }
        if (glowEl) {
          glowEl.style.transition = 'opacity 40ms ease-out';
          glowEl.style.opacity = '1';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 40ms ease-out';
          sheetEl.style.opacity = '0.42';
        }
      }, 145);

      // Extinção rápida do raio + decaimento suave do brilho difuso (~300 ms)
      scheduleTimer(entry, () => {
        if (forkEl) {
          forkEl.style.transition = 'opacity 75ms ease-out';
          forkEl.style.opacity = '0';
        }
        if (glowEl) {
          glowEl.style.transition = 'opacity 310ms ease-out';
          glowEl.style.opacity = '0.07';
        }
        if (sheetEl) {
          sheetEl.style.transition = 'opacity 280ms ease-out';
          sheetEl.style.opacity = '0';
        }
      }, 215);
    }

    const nextGap = entry.minGap + Math.random() * (entry.maxGap - entry.minGap);
    scheduleTimer(entry, () => triggerLightningDischarge(entry), nextGap);
  }

  function registerLightningFrame(frame, card, cardIndex, isModal, glowEl, forkEl, sheetEl) {
    const entry = {
      frame,
      isModal,
      cardIndex,
      glowEl,
      forkEl,
      sheetEl,
      staticGlowBg: card.lightningGlow ? card.lightningGlow.background : '',
      staticGlowOp: card.lightningGlow ? card.lightningGlow.opacity : 0.72,
      staticForkOp: card.lightningFork ? card.lightningFork.opacity : 0.92,
      staticForkTransform: card.lightningFork ? (card.lightningFork.transform || 'scale(1.16)') : 'scale(1.16)',
      colorA: (card.lightningGlow && card.lightningGlow.colorA) || 'rgba(198, 226, 255, 0.68)',
      colorB: (card.lightningGlow && card.lightningGlow.colorB) || 'rgba(132, 178, 250, 0.26)',
      minGap: (card.lightningFork && card.lightningFork.minGap) || 4000,
      maxGap: (card.lightningFork && card.lightningFork.maxGap) || 9000,
      timers: [],
    };
    lightningEntries.set(frame, entry);
    return entry;
  }

  function syncLightningEngine() {
    const modalOpen = state.modalIndex >= 0;

    for (const [frame, entry] of lightningEntries.entries()) {
      if (!frame.isConnected) {
        clearEntryTimers(entry);
        lightningEntries.delete(frame);
        continue;
      }

      if (state.motion !== 'animated') {
        restoreLightningStatic(entry);
        continue;
      }

      if (modalOpen && !entry.isModal) {
        clearEntryTimers(entry);
        setLightningIdle(entry);
        continue;
      }

      if (entry.timers.length === 0) {
        setLightningIdle(entry);
        // Desfasamento inicial natural entre cartões de trovoada (09 vs 10, WMO 95 vs 96 vs 99)
        const staggerMs = entry.isModal
          ? 1200 + Math.random() * 1400
          : 1100 + ((entry.cardIndex * 1350) % 3400) + Math.random() * 1400;
        scheduleTimer(entry, () => triggerLightningDischarge(entry), staggerMs);
      }
    }
  }

  function getPhaseById(id) {
    return SKY_PHASES.find((p) => p.id === id) || SKY_PHASES[5];
  }

  function applyMask(el, mask) {
    if (!mask) return;
    el.style.webkitMaskImage = mask;
    el.style.maskImage = mask;
  }

  function buildConveyorLayer(src, cfg, wrapClass, animDelay) {
    const wrap = document.createElement('div');
    wrap.className = `layer ${wrapClass}`;
    applyMask(wrap, cfg.mask);

    const track = document.createElement('div');
    track.className = 'conveyor-track';
    track.style.setProperty('--layer-opacity', String(cfg.opacity));
    if (cfg.filter) track.style.setProperty('--card-filter', cfg.filter);
    if (cfg.transform) track.style.setProperty('--card-transform', cfg.transform);
    if (cfg.paneBOpacity !== undefined) track.style.setProperty('--pane-b-opacity', String(cfg.paneBOpacity));
    track.style.setProperty('--conveyor-dur', cfg.dur || '90s');
    track.style.setProperty('--conveyor-delay', animDelay);

    ['pane-a', 'pane-b'].forEach((paneClass) => {
      const img = document.createElement('img');
      img.className = `conveyor-pane ${paneClass}`;
      img.src = src;
      img.alt = '';
      img.decoding = 'async';
      track.appendChild(img);
    });

    wrap.appendChild(track);
    return wrap;
  }

  function buildFrameElement(card, cardIndex, isModal = false) {
    const textures = getProceduralTextures();
    const fxProfile = resolveCardFxProfile(card);
    const frame = document.createElement('div');
    frame.className = 'wmo-frame' + (card.clearBreathe ? ' is-clear-breathe' : '');
    frame.style.setProperty('--star-vis', String(fxProfile.starVis));
    frame.style.setProperty('--rays-vis', String(fxProfile.raysVis));
    frame.style.setProperty('--corona-vis', String(fxProfile.coronaVis));
    frame.style.setProperty('--horizon-vis', String(fxProfile.horizonVis));

    // Grupo base isolado (isolation: isolate, z-index: 1) para que mix-blend-mode: screen
    // do Sol/Lua, corona e raios nunca vaze por cima das nuvens (mix-blend-mode: normal).
    const backdrop = document.createElement('div');
    backdrop.className = 'sky-backdrop-stack';

    // 1. Céu base (10 fases reais)
    const sky = document.createElement('img');
    sky.className = 'layer layer-img sky-base';
    sky.alt = '';
    sky.decoding = 'async';
    backdrop.appendChild(sky);

    // 2. Canvas leve de estrelas cintilantes + estrelas cadentes (apenas se starVis > 0)
    if (fxProfile.starVis > 0) {
      const starCanvas = document.createElement('canvas');
      starCanvas.className = 'layer phase-sky-canvas';
      starCanvas.width = isModal ? 960 : 320;
      starCanvas.height = isModal ? 540 : 180;
      backdrop.appendChild(starCanvas);
      registerStarCanvas(starCanvas, fxProfile.starVis, isModal, 4201 + cardIndex * 137);
    }

    const horizonGlow = document.createElement('div');
    horizonGlow.className = 'fx-horizon-glow';
    backdrop.appendChild(horizonGlow);

    // 3. Corona solar/lunar e raios atmosféricos (estritamente atrás das nuvens)
    if (fxProfile.coronaVis > 0) {
      const coronaA = document.createElement('div');
      coronaA.className = 'fx-corona fx-corona-a';
      applyMask(coronaA, card.celestialMask);
      const coronaB = document.createElement('div');
      coronaB.className = 'fx-corona fx-corona-b';
      applyMask(coronaB, card.celestialMask);
      backdrop.appendChild(coronaA);
      backdrop.appendChild(coronaB);
    }

    if (fxProfile.raysVis > 0) {
      const raysWrap = document.createElement('div');
      raysWrap.className = 'layer fx-sun-rays-wrap';
      applyMask(raysWrap, card.celestialMask);
      const rays = document.createElement('div');
      rays.className = 'fx-sun-rays';
      raysWrap.appendChild(rays);
      backdrop.appendChild(raysWrap);
    }

    // 4. Astro real (Sol / Lua) presente em TODOS os climas, estritamente atrás das nuvens
    const celLayer = document.createElement('div');
    celLayer.className = 'layer celestial-layer';
    celLayer.dataset.celestialVis = String(card.celestialVis ?? 0.5);
    applyMask(celLayer, card.celestialMask);
    const celImg = document.createElement('img');
    celImg.className = 'celestial-sprite';
    celImg.alt = '';
    celImg.decoding = 'async';
    if (card.celestialBlur) celImg.style.setProperty('--celestial-blur', card.celestialBlur);
    if (card.celestialContrast !== undefined) celImg.style.setProperty('--celestial-contrast', String(card.celestialContrast));
    celLayer.appendChild(celImg);
    backdrop.appendChild(celLayer);

    frame.appendChild(backdrop);

    // 5. Tint atmosférico
    if (card.tint) {
      const tint = document.createElement('div');
      tint.className = 'layer atmo-tint';
      tint.style.background = card.tint;
      frame.appendChild(tint);
    }

    // 6. Abertura de sol / claridade lateral (sunBreak)
    if (card.sunBreak) {
      const sb = document.createElement('div');
      sb.className = 'layer sun-break';
      sb.style.setProperty('--layer-opacity', String(card.sunBreak.opacity));
      sb.style.background = card.sunBreak.background;
      frame.appendChild(sb);
    }

    const animDelay = `${-((cardIndex * 3.7) % 18).toFixed(1)}s`;

    // 7. Nuvens altas (cumulus -> esteira contínua unidirecional à frente do astro)
    if (card.cumulus) {
      frame.appendChild(
        buildConveyorLayer(ASSETS.cumulus, card.cumulus, 'cloud-wrap', animDelay)
      );
    }

    // 8. Nuvens densas / tempestade (stormCloud -> esteira contínua unidirecional à frente do astro)
    if (card.stormCloud) {
      const stormDelay = `${-(((cardIndex * 3.7) + 5.1) % 18).toFixed(1)}s`;
      frame.appendChild(
        buildConveyorLayer(ASSETS.stormCloud, card.stormCloud, 'cloud-wrap storm-wrap', stormDelay)
      );
    }

    // 8. Iluminação interna de trovoada (sheet flash + lightningGlow) e raio (lightningFork)
    let sheetEl = null;
    let glowEl = null;
    let forkEl = null;

    if (card.lightningGlow || card.lightningFork) {
      sheetEl = document.createElement('div');
      sheetEl.className = 'layer lightning-sheet';
      frame.appendChild(sheetEl);
    }

    if (card.lightningGlow) {
      glowEl = document.createElement('div');
      glowEl.className = 'layer lightning-glow';
      glowEl.style.background = card.lightningGlow.background;
      glowEl.style.setProperty('--layer-opacity', String(card.lightningGlow.opacity));
      frame.appendChild(glowEl);
    }

    if (card.lightningFork) {
      const wrap = document.createElement('div');
      wrap.className = 'layer lightning-fork-wrap';

      forkEl = document.createElement('img');
      forkEl.className = 'lightning-fork';
      forkEl.src = ASSETS.lightningFork;
      forkEl.alt = '';
      forkEl.decoding = 'async';
      forkEl.style.setProperty('--layer-opacity', String(card.lightningFork.opacity));
      if (card.lightningFork.transform) forkEl.style.setProperty('--card-transform', card.lightningFork.transform);
      wrap.appendChild(forkEl);
      frame.appendChild(wrap);
    }

    if (card.lightningGlow || card.lightningFork) {
      registerLightningFrame(frame, card, cardIndex, isModal, glowEl, forkEl, sheetEl);
    }

    // 10. Neblina / nevoeiro (mist -> esteira contínua muito lenta)
    if (card.mist) {
      const mistDelay = `${-(((cardIndex * 4.3) + 8.5) % 24).toFixed(1)}s`;
      frame.appendChild(
        buildConveyorLayer(ASSETS.mist, card.mist, 'mist-wrap', mistDelay)
      );
    }

    // 11. Chuva distante e próxima (rainFar / rainNear)
    const addRainLayer = (cfg) => {
      if (!cfg) return;
      const wrap = document.createElement('div');
      wrap.className = 'layer precip-wrap rain-wrap';
      applyMask(wrap, cfg.mask);

      const tile = document.createElement('div');
      tile.className = 'precip-tile rain-tile';
      tile.style.backgroundImage = `url('${ASSETS.rain}')`;
      tile.style.backgroundSize = cfg.size || '440px 440px';
      tile.style.setProperty('--layer-opacity', String(cfg.opacity));
      if (cfg.transform) tile.style.setProperty('--card-transform', cfg.transform);
      tile.style.setProperty('--rain-dur', cfg.dur || '1.2s');
      tile.style.setProperty('--rain-dy', `${cfg.dy || 440}px`);
      tile.style.setProperty('--rain-dx', `${cfg.dx || 0}px`);
      tile.style.setProperty('--rain-x0', `${cfg.x0 || 0}px`);
      tile.style.setProperty('--rain-y0', `${cfg.y0 || 0}px`);
      tile.style.backgroundPosition = `${cfg.x0 || 0}px ${cfg.y0 || 0}px`;
      wrap.appendChild(tile);
      frame.appendChild(wrap);
    };
    addRainLayer(card.rainFar);
    addRainLayer(card.rainNear);

    // 12. Neve / Grãos de neve (snowFar / snowNear)
    const addSnowLayer = (cfg) => {
      if (!cfg) return;
      const wrap = document.createElement('div');
      wrap.className = 'layer precip-wrap snow-wrap';
      applyMask(wrap, cfg.mask);

      const tile = document.createElement('div');
      tile.className = 'precip-tile snow-tile';
      tile.style.backgroundImage = `url('${cfg.useGrains ? textures.snowGrains : ASSETS.snow}')`;
      tile.style.backgroundSize = cfg.size || '420px 420px';
      tile.style.setProperty('--layer-opacity', String(cfg.opacity));
      if (cfg.transform) tile.style.setProperty('--card-transform', cfg.transform);
      tile.style.setProperty('--snow-dur', cfg.dur || '8.5s');
      tile.style.setProperty('--snow-dy', `${cfg.dy || 420}px`);
      tile.style.setProperty('--snow-dx', `${cfg.dx || 0}px`);
      tile.style.setProperty('--snow-sway', `${cfg.sway || 24}px`);
      tile.style.setProperty('--snow-x0', `${cfg.x0 || 0}px`);
      tile.style.setProperty('--snow-y0', `${cfg.y0 || 0}px`);
      tile.style.backgroundPosition = `${cfg.x0 || 0}px ${cfg.y0 || 0}px`;
      wrap.appendChild(tile);
      frame.appendChild(wrap);
    };
    addSnowLayer(card.snowFar);
    addSnowLayer(card.snowNear);

    // 13. Granizo dedicado (hailFar / hailNear -> textura procedural offline)
    const addHailLayer = (cfg, dataUri) => {
      if (!cfg) return;
      const wrap = document.createElement('div');
      wrap.className = 'layer precip-wrap hail-wrap';
      applyMask(wrap, cfg.mask);

      const tile = document.createElement('div');
      tile.className = 'precip-tile hail-tile';
      tile.style.backgroundImage = `url('${dataUri}')`;
      tile.style.backgroundSize = cfg.size || '360px 360px';
      tile.style.setProperty('--layer-opacity', String(cfg.opacity));
      if (cfg.transform) tile.style.setProperty('--card-transform', cfg.transform);
      tile.style.setProperty('--hail-dur', cfg.dur || '0.52s');
      tile.style.setProperty('--hail-dy', `${cfg.dy || 360}px`);
      tile.style.setProperty('--hail-dx', `${cfg.dx || -80}px`);
      tile.style.setProperty('--hail-x0', `${cfg.x0 || 0}px`);
      tile.style.setProperty('--hail-y0', `${cfg.y0 || 0}px`);
      tile.style.backgroundPosition = `${cfg.x0 || 0}px ${cfg.y0 || 0}px`;
      wrap.appendChild(tile);
      frame.appendChild(wrap);
    };
    addHailLayer(card.hailFar, textures.hailFar);
    addHailLayer(card.hailNear, textures.hailNear);

    updateFramePhase(frame, getPhaseById(state.phaseId));
    return frame;
  }

  function updateFramePhase(frame, phase) {
    frame.style.setProperty('--astro-x', phase.astroX || '68%');
    frame.style.setProperty('--astro-y', phase.astroY || '22%');

    const sky = frame.querySelector('.sky-base');
    if (sky) {
      if (phase.file) {
        if (sky.getAttribute('src') !== phase.file) sky.src = phase.file;
      } else {
        sky.removeAttribute('src');
      }
    }

    const celLayer = frame.querySelector('.celestial-layer');
    const celImg = frame.querySelector('.celestial-sprite');
    if (celLayer && celImg) {
      const vis = parseFloat(celLayer.dataset.celestialVis || '0.32');
      let celCfg = phase.celestial;
      if (phase.id === 'transparente') {
        celCfg = state.transparentAstro === 'moon'
          ? { src: ASSETS.moonFull, size: '15%', baseOpacity: 0.90 }
          : { src: ASSETS.sunDay, size: '21%', baseOpacity: 0.88 };
      }
      if (celCfg && vis > 0.01) {
        if (celImg.getAttribute('src') !== celCfg.src) {
          celImg.src = celCfg.src;
        }
        const isMoon = celCfg.src === ASSETS.moonFull;
        celImg.classList.toggle('is-moon', isMoon);
        celImg.classList.toggle('is-sun', !isMoon);
        celLayer.style.setProperty('--celestial-opacity', String((vis * celCfg.baseOpacity).toFixed(3)));
        celImg.style.setProperty('--celestial-size', celCfg.size);
      } else {
        celLayer.style.setProperty('--celestial-opacity', '0');
      }
    }
  }

  function applyGlobalPhase(phaseId) {
    const phase = getPhaseById(phaseId);
    state.phaseId = phase.id;

    SKY_PHASES.forEach((p) => {
      document.body.classList.toggle(`phase-${p.id}`, p.id === phase.id);
    });
    document.body.classList.toggle('transparent-moon', phase.id === 'transparente' && state.transparentAstro === 'moon');

    document.querySelectorAll('.transparent-astro-group').forEach((grp) => {
      grp.classList.toggle('hidden', phase.id !== 'transparente');
    });
    document.querySelectorAll('[data-trans-astro]').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.transAstro === state.transparentAstro);
    });

    document.querySelectorAll('.phase-chip').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.phase === phase.id);
    });

    document.querySelectorAll('.wmo-frame').forEach((frame) => {
      updateFramePhase(frame, phase);
    });

    const tvClockTime = document.getElementById('modalTvClockTime');
    if (tvClockTime) tvClockTime.textContent = phase.clock;

    const status = document.getElementById('phaseStatusBadge');
    if (status) {
      status.textContent = `Fase: ${phase.label} · ${state.motion === 'animated' ? 'Animado (> 2 GB)' : 'Estático (≤ 2 GB)'}`;
    }

    syncModalMeteorButton();
    syncStarEngine();
    syncLightningEngine();
  }

  function applyGlobalMotion(motion) {
    state.motion = motion === 'static' ? 'static' : 'animated';
    document.body.classList.toggle('mode-animated', state.motion === 'animated');
    document.body.classList.toggle('mode-static', state.motion === 'static');

    document.querySelectorAll('[data-motion]').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.motion === state.motion);
    });

    const phase = getPhaseById(state.phaseId);
    const status = document.getElementById('phaseStatusBadge');
    if (status) {
      status.textContent = `Fase: ${phase.label} · ${state.motion === 'animated' ? 'Animado (> 2 GB)' : 'Estático (≤ 2 GB)'}`;
    }

    syncModalMeteorButton();
    syncStarEngine();
    syncLightningEngine();
  }

  /* =====================================================================
     BARRA GLOBAL DE CONTROLOS + MODAL 16:9 TV
     ===================================================================== */
  function buildPhaseChipsHtml() {
    return SKY_PHASES.map(
      (p) => `<button type="button" class="phase-chip${p.id === state.phaseId ? ' active' : ''}" data-phase="${p.id}">${p.label}</button>`
    ).join('');
  }

  function renderControls(targetEl) {
    targetEl.innerHTML = `
      <div class="controls-row">
        <div class="control-group">
          <span class="control-label">Perfil</span>
          <div class="seg" role="group" aria-label="Perfil de desempenho">
            <button type="button" class="seg-btn" data-motion="static">Estático (≤ 2 GB)</button>
            <button type="button" class="seg-btn active" data-motion="animated">Animado (&gt; 2 GB)</button>
          </div>
        </div>
        <div class="control-group transparent-astro-group hidden">
          <span class="control-label">Astro (Transparente)</span>
          <div class="seg" role="group" aria-label="Astro no modo Transparente">
            <button type="button" class="seg-btn active" data-trans-astro="sun">☀ Sol</button>
            <button type="button" class="seg-btn" data-trans-astro="moon">☾ Lua</button>
          </div>
        </div>
        <div class="control-group">
          <span class="control-label">Dica</span>
          <span style="font-size:12px; color:var(--muted);">Clique em qualquer cartão para abrir em ecrã cheio 16:9 (com setas ←/→ e Relógio TV)</span>
        </div>
      </div>
      <div class="controls-row">
        <div class="control-group">
          <span class="control-label">Fase de Céu (10 Reais)</span>
          <div class="phase-chips">${buildPhaseChipsHtml()}</div>
        </div>
      </div>
    `;
  }

  function ensureModal() {
    let backdrop = document.getElementById('tvModalBackdrop');
    if (backdrop) return backdrop;

    backdrop = document.createElement('div');
    backdrop.id = 'tvModalBackdrop';
    backdrop.className = 'modal-backdrop hidden';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.innerHTML = `
      <div class="modal-dialog">
        <div class="modal-header">
          <div class="modal-title-group">
            <span class="wmo-badge" id="modalBadge">WMO 0</span>
            <h2 class="modal-title" id="modalTitle">Céu limpo</h2>
            <span class="modal-counter" id="modalCounter">1 / 28</span>
          </div>
          <div class="modal-actions">
            <button type="button" class="modal-btn" id="modalMeteorBtn" title="Disparar estrela cadente (ativo nas fases noturnas/transparente em modo Animado e céu limpo/pouco nublado)">✦ Estrela cadente</button>
            <button type="button" class="modal-btn" id="modalClockToggle">Mostrar Relógio TV</button>
            <button type="button" class="modal-btn" id="modalPrevBtn" title="Anterior (Seta Esquerda)">← Anterior</button>
            <button type="button" class="modal-btn" id="modalNextBtn" title="Seguinte (Seta Direita)">Seguinte →</button>
            <button type="button" class="modal-btn" id="modalCloseBtn" title="Fechar (Esc)">✕ Fechar</button>
          </div>
        </div>

        <div class="modal-stage-wrap">
          <div id="modalFrameSlot"></div>
          <div class="tv-clock-overlay" id="modalTvClock">
            <div class="tv-clock-top">
              <div class="tv-nav-pill">
                <span class="tv-nav-item active">Início</span>
                <span class="tv-nav-item">Apps</span>
                <span class="tv-nav-item">Definições</span>
              </div>
              <div class="tv-clock-readout">
                <div class="tv-clock-time" id="modalTvClockTime">12:30</div>
                <div class="tv-clock-weather" id="modalTvClockWeather">Céu limpo · 22 °C</div>
              </div>
            </div>
            <div class="tv-clock-hint">Validação de legibilidade no terço superior · 16:9 Google TV</div>
          </div>
        </div>

        <div id="modalExtraMeta"></div>

        <div class="modal-controls">
          <div class="control-group">
            <div class="seg" role="group" aria-label="Perfil no modal">
              <button type="button" class="seg-btn" data-motion="static">Estático (≤ 2 GB)</button>
              <button type="button" class="seg-btn active" data-motion="animated">Animado (&gt; 2 GB)</button>
            </div>
            <div class="seg transparent-astro-group hidden" role="group" aria-label="Astro no modo Transparente">
              <button type="button" class="seg-btn active" data-trans-astro="sun">☀ Sol</button>
              <button type="button" class="seg-btn" data-trans-astro="moon">☾ Lua</button>
            </div>
          </div>
          <div class="phase-chips">${buildPhaseChipsHtml()}</div>
        </div>
      </div>
    `;

    document.body.appendChild(backdrop);

    backdrop.addEventListener('click', (ev) => {
      if (ev.target === backdrop) closeModal();
    });
    document.getElementById('modalCloseBtn').addEventListener('click', closeModal);
    document.getElementById('modalPrevBtn').addEventListener('click', () => stepModal(-1));
    document.getElementById('modalNextBtn').addEventListener('click', () => stepModal(1));
    document.getElementById('modalClockToggle').addEventListener('click', () => {
      state.showTvClock = !state.showTvClock;
      syncModalClock();
    });
    document.getElementById('modalMeteorBtn').addEventListener('click', () => {
      triggerModalShootingStar();
    });

    document.addEventListener('keydown', (ev) => {
      if (state.modalIndex < 0) return;
      if (ev.key === 'Escape') closeModal();
      else if (ev.key === 'ArrowLeft') stepModal(-1);
      else if (ev.key === 'ArrowRight') stepModal(1);
    });

    return backdrop;
  }

  function syncModalClock() {
    const overlay = document.getElementById('modalTvClock');
    const btn = document.getElementById('modalClockToggle');
    if (overlay) overlay.classList.toggle('visible', state.showTvClock);
    if (btn) {
      btn.classList.toggle('active', state.showTvClock);
      btn.textContent = state.showTvClock ? 'Ocultar Relógio TV' : 'Mostrar Relógio TV';
    }
  }

  function syncModalMeteorButton() {
    const btn = document.getElementById('modalMeteorBtn');
    if (!btn) return;
    const phase = getPhaseById(state.phaseId);
    const card = state.modalIndex >= 0 ? state.flatCards[state.modalIndex] : null;
    const fx = card ? resolveCardFxProfile(card) : { starVis: 0 };
    const enabled = state.motion === 'animated' && Boolean(phase.allowShootingStars) && fx.starVis > 0;
    btn.disabled = !enabled;
    if (enabled) {
      btn.title = 'Disparar uma estrela cadente de imediato';
    } else if (state.motion !== 'animated') {
      btn.title = 'Disponível apenas no modo Animado (> 2 GB)';
    } else if (!phase.allowShootingStars) {
      btn.title = 'Disponível nas fases noturnas (Noite, Alvorada, Crepúsculo) ou Transparente';
    } else {
      btn.title = 'Ocultado automaticamente pela cobertura de nuvens/precipitação deste clima';
    }
  }

  function openModal(index) {
    if (!state.flatCards.length) return;
    ensureModal();
    state.modalIndex = ((index % state.flatCards.length) + state.flatCards.length) % state.flatCards.length;
    const card = state.flatCards[state.modalIndex];

    document.getElementById('modalBadge').textContent = card.code;
    document.getElementById('modalTitle').textContent = card.label;
    document.getElementById('modalCounter').textContent = `${state.modalIndex + 1} / ${state.flatCards.length}`;

    const phase = getPhaseById(state.phaseId);
    document.getElementById('modalTvClockTime').textContent = phase.clock;
    document.getElementById('modalTvClockWeather').textContent = `${card.label} · ${card.temp || '18 °C'}`;

    if (modalStarCanvas) {
      starCanvases.delete(modalStarCanvas);
      modalStarCanvas = null;
    }

    const slot = document.getElementById('modalFrameSlot');
    slot.innerHTML = '';
    slot.appendChild(buildFrameElement(card, state.modalIndex, true));

    const extra = document.getElementById('modalExtraMeta');
    if (card.wmoCodes && card.wmoCodes.length) {
      const badges = card.wmoCodes.map((c) => `<span class="wmo-badge sub-code">${c}</span>`).join('');
      extra.innerHTML = `
        <div class="wmo-meta">
          ${card.desc ? `<p class="wmo-desc">${card.desc}</p>` : ''}
          <div class="wmo-badges-wrap">${badges}</div>
        </div>
      `;
    } else {
      extra.innerHTML = '';
    }

    document.getElementById('tvModalBackdrop').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    syncModalClock();
    applyGlobalPhase(state.phaseId);
    applyGlobalMotion(state.motion);
  }

  function stepModal(delta) {
    if (state.modalIndex < 0) return;
    openModal(state.modalIndex + delta);
  }

  function closeModal() {
    state.modalIndex = -1;
    if (modalStarCanvas) {
      starCanvases.delete(modalStarCanvas);
      modalStarCanvas = null;
    }
    const backdrop = document.getElementById('tvModalBackdrop');
    if (backdrop) backdrop.classList.add('hidden');
    document.body.style.overflow = '';
    syncStarEngine();
    syncLightningEngine();
  }

  function bindGlobalControlDelegates() {
    document.addEventListener('click', (ev) => {
      const phaseBtn = ev.target.closest('.phase-chip');
      if (phaseBtn && phaseBtn.dataset.phase) {
        applyGlobalPhase(phaseBtn.dataset.phase);
        return;
      }
      const motionBtn = ev.target.closest('[data-motion]');
      if (motionBtn && motionBtn.dataset.motion) {
        applyGlobalMotion(motionBtn.dataset.motion);
        return;
      }
      const transBtn = ev.target.closest('[data-trans-astro]');
      if (transBtn && transBtn.dataset.transAstro) {
        state.transparentAstro = transBtn.dataset.transAstro === 'moon' ? 'moon' : 'sun';
        applyGlobalPhase(state.phaseId);
      }
    });
  }

  function createCardArticle(card, flatIndex, isRecommended) {
    const article = document.createElement('article');
    article.className = 'wmo-card';
    article.tabIndex = 0;
    article.setAttribute('role', 'button');
    article.setAttribute('aria-label', `${card.code} — ${card.label}`);

    const frame = buildFrameElement(card, flatIndex);
    article.appendChild(frame);

    const meta = document.createElement('div');
    meta.className = 'wmo-meta';

    if (isRecommended) {
      const badges = (card.wmoCodes || []).map((c) => `<span class="wmo-badge sub-code">${c}</span>`).join('');
      meta.innerHTML = `
        <div class="wmo-meta-row">
          <span class="wmo-badge">${card.code}</span>
          <span class="wmo-label">${card.label}</span>
        </div>
        ${card.desc ? `<p class="wmo-desc">${card.desc}</p>` : ''}
        <div class="wmo-badges-wrap">${badges}</div>
      `;
    } else {
      meta.innerHTML = `
        <div class="wmo-meta-row">
          <span class="wmo-badge">${card.code}</span>
          <span class="wmo-label">${card.label}</span>
        </div>
      `;
    }

    article.appendChild(meta);
    article.addEventListener('click', () => openModal(flatIndex));
    article.addEventListener('keydown', (ev) => {
      if (ev.key === 'Enter' || ev.key === ' ') {
        ev.preventDefault();
        openModal(flatIndex);
      }
    });

    return article;
  }

  function applyUrlParams() {
    const params = new URLSearchParams(window.location.search);
    const phase = params.get('phase');
    const motion = params.get('motion');
    if (phase && SKY_PHASES.some((p) => p.id === phase)) {
      state.phaseId = phase;
    }
    if (motion === 'static' || motion === 'animated') {
      state.motion = motion;
    }
  }

  function initCatalogPage(catalogType) {
    applyUrlParams();

    const controlsRoot = document.getElementById('globalControls');
    if (controlsRoot) renderControls(controlsRoot);

    const root = document.getElementById('catalogRoot');
    if (!root) return;
    root.innerHTML = '';
    state.flatCards = [];

    if (catalogType === 'wmo28') {
      WMO_28_FAMILIES.forEach((fam) => {
        const section = document.createElement('section');
        section.className = 'family-section';

        const header = document.createElement('div');
        header.className = 'family-header';
        header.innerHTML = `
          <div class="family-title-wrap">
            <span class="family-index">${fam.index}</span>
            <h2 class="family-title">${fam.title}</h2>
          </div>
          <span class="family-meta">${fam.meta}</span>
        `;
        section.appendChild(header);

        const grid = document.createElement('div');
        grid.className = `cards-grid ${fam.gridClass}`.trim();

        fam.cards.forEach((card) => {
          const idx = state.flatCards.length;
          state.flatCards.push(card);
          grid.appendChild(createCardArticle(card, idx, false));
        });

        section.appendChild(grid);
        root.appendChild(section);
      });
    } else if (catalogType === 'wmo10') {
      const grid = document.createElement('div');
      grid.className = 'cards-grid recommended-grid';

      WMO_10_RECOMMENDED.forEach((card) => {
        const idx = state.flatCards.length;
        state.flatCards.push(card);
        grid.appendChild(createCardArticle(card, idx, true));
      });

      root.appendChild(grid);
    }

    bindGlobalControlDelegates();
    ensureModal();
    applyGlobalPhase(state.phaseId);
    applyGlobalMotion(state.motion);
  }

  window.PureGWmoCatalog = {
    init: initCatalogPage,
    SKY_PHASES,
    WMO_28_FAMILIES,
    WMO_10_RECOMMENDED,
  };
})();
