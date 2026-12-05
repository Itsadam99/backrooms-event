// Un figurant pour les aperçus : modèle de joueur texturé avec sa skin (calques de base et extérieur), et les mêmes
// poses que FigurantRenderer.java (angles, fondu entre deux poses, accroupi). Le personnage regarde +z.
(function () {
  const U = {
    head: { top: [8, 0], bottom: [16, 0], right: [0, 8], front: [8, 8], left: [16, 8], back: [24, 8], s: [8, 8, 8] },
    hat: { top: [40, 0], bottom: [48, 0], right: [32, 8], front: [40, 8], left: [48, 8], back: [56, 8], s: [8, 8, 8] },
    body: { top: [20, 16], bottom: [28, 16], right: [16, 20], front: [20, 20], left: [28, 20], back: [32, 20], s: [8, 12, 4] },
    jacket: { top: [20, 32], bottom: [28, 32], right: [16, 36], front: [20, 36], left: [28, 36], back: [32, 36], s: [8, 12, 4] },
    rarm: { top: [44, 16], bottom: [48, 16], right: [40, 20], front: [44, 20], left: [48, 20], back: [52, 20], s: [4, 12, 4] },
    rsleeve: { top: [44, 32], bottom: [48, 32], right: [40, 36], front: [44, 36], left: [48, 36], back: [52, 36], s: [4, 12, 4] },
    larm: { top: [36, 48], bottom: [40, 48], right: [32, 52], front: [36, 52], left: [40, 52], back: [44, 52], s: [4, 12, 4] },
    lsleeve: { top: [52, 48], bottom: [56, 48], right: [48, 52], front: [52, 52], left: [56, 52], back: [60, 52], s: [4, 12, 4] },
    rleg: { top: [4, 16], bottom: [8, 16], right: [0, 20], front: [4, 20], left: [8, 20], back: [12, 20], s: [4, 12, 4] },
    rpants: { top: [4, 32], bottom: [8, 32], right: [0, 36], front: [4, 36], left: [8, 36], back: [12, 36], s: [4, 12, 4] },
    lleg: { top: [20, 48], bottom: [24, 48], right: [16, 52], front: [20, 52], left: [24, 52], back: [28, 52], s: [4, 12, 4] },
    lpants: { top: [4, 48], bottom: [8, 48], right: [0, 52], front: [4, 52], left: [8, 52], back: [12, 52], s: [4, 12, 4] },
  };
  function cube(THREE, tex, name, grow, overlay) {
    const u = U[name], [w, h, d] = u.s;
    const g = new THREE.BoxGeometry((w + grow) / 16, (h + grow) / 16, (d + grow) / 16);
    const order = ['left', 'right', 'top', 'bottom', 'front', 'back'];
    const dims = { left: [d, h], right: [d, h], top: [w, d], bottom: [w, d], front: [w, h], back: [w, h] };
    const uv = g.attributes.uv;
    order.forEach((f, i) => {
      const [x0, y0] = u[f], [fw, fh] = dims[f];
      const u0 = x0 / 64, u1 = (x0 + fw) / 64, vt = 1 - y0 / 64, vb = 1 - (y0 + fh) / 64;
      uv.setXY(i * 4, u0, vt); uv.setXY(i * 4 + 1, u1, vt); uv.setXY(i * 4 + 2, u0, vb); uv.setXY(i * 4 + 3, u1, vb);
    });
    return new THREE.Mesh(g, new THREE.MeshLambertMaterial({ map: tex, transparent: overlay, alphaTest: 0.1, side: overlay ? THREE.DoubleSide : THREE.FrontSide }));
  }
  // Une partie : un pivot (épaule, hanche, cou), le pavé décalé sous ou sur le pivot comme dans le modèle du jeu.
  function limb(THREE, tex, base, over, hg, px, py, cx, cy) {
    const pivot = new THREE.Group(); pivot.position.set(px / 16, py / 16, 0);
    for (const [n, g, o] of [[base, 0, false], [over, hg, true]]) { const m = cube(THREE, tex, n, g, o); m.position.set(cx / 16, cy / 16, 0); pivot.add(m); }
    return pivot;
  }
  window.makePlayer = function (THREE, tex) {
    const root = new THREE.Group(), lower = new THREE.Group(); root.add(lower);
    const p = {
      head: limb(THREE, tex, 'head', 'hat', 1, 0, 24, 0, 4),
      body: limb(THREE, tex, 'body', 'jacket', 0.5, 0, 24, 0, -6),
      rarm: limb(THREE, tex, 'rarm', 'rsleeve', 0.5, -5, 22, -1, -4),
      larm: limb(THREE, tex, 'larm', 'lsleeve', 0.5, 5, 22, 1, -4),
      rleg: limb(THREE, tex, 'rleg', 'rpants', 0.5, -1.9, 12, 0, -6),
      lleg: limb(THREE, tex, 'lleg', 'lpants', 0.5, 1.9, 12, 0, -6),
    };
    Object.values(p).forEach(x => lower.add(x));
    return { root, lower, p };
  };

  // ---------------------------------------------------------------- les poses (copie de FigurantRenderer.pose)
  const N = 18, [HP, HY, HR, BP, BY, RAP, RAY, RAR, LAP, LAY, LAR, RLP, RLY, RLR, LLP, LLY, LLR, CROUCH] = [...Array(N).keys()];
  const S = Math.sin, C = Math.cos, PI = Math.PI;
  function pose(pose, t, v) {
    v.fill(0);
    const br = S(t * 1.3);
    v[RAR] = 0.06 + 0.03 * br; v[LAR] = -0.06 - 0.03 * br; v[RAP] = 0.04 * S(t * 0.9); v[LAP] = -0.04 * S(t * 0.9); v[HP] = 0.02 * br;
    switch (pose) {
      case 'walk': v[HP] = 0.03; break;
      case 'crouch': v[CROUCH] = 1; v[RAP] = -0.45 + 0.05 * br; v[LAP] = -0.4; v[HP] = -0.15; break;
      case 'sit': case 'sit_monitor':
        v[RLP] = -1.41; v[RLY] = 0.31; v[RLR] = 0.08; v[LLP] = -1.41; v[LLY] = -0.31; v[LLR] = -0.08; v[RAP] = -0.62; v[LAP] = -0.58;
        if (pose === 'sit_monitor') { v[HP] = 0.25; v[RAP] = -0.9 + 0.1 * S(t * 2.1); v[RAY] = -0.3; }
        break;
      case 'sit_ground': v[RLP] = -1.45; v[RLY] = 0.2; v[LLP] = -1.35; v[LLY] = -0.25; v[BP] = -0.25; v[RAP] = 0.75; v[RAR] = 0.35; v[LAP] = 0.75; v[LAR] = -0.35; v[HP] = -0.1; break;
      case 'laugh_ground': v[RLP] = -1.45; v[RLY] = 0.2; v[LLP] = -1.35; v[LLY] = -0.25; v[BP] = -0.3 + 0.04 * S(t * 18); v[RAP] = -0.6; v[RAY] = -0.5; v[LAP] = 0.75; v[LAR] = -0.35; v[HP] = -0.3 + 0.07 * S(t * 18); break;
      case 'arms_up': { const sh = S(t * 9) * 0.15; v[RAP] = -2.8 + sh; v[LAP] = -2.8 - sh; v[RAR] = 0.35; v[LAR] = -0.35; v[HP] = -0.3; v[RLR] = 0.1; v[LLR] = -0.1; break; }
      case 'chest_beat': { const b = S(t * 14) * 0.38; v[RAP] = -1.15 + b; v[RAY] = -0.55; v[LAP] = -1.15 - b; v[LAY] = 0.55; v[HP] = -0.4 + 0.06 * S(t * 7); v[RLR] = 0.14; v[LLR] = -0.14; v[BP] = -0.08; break; }
      case 'jump': v[RAP] = -2.2; v[LAP] = -2.0; v[RAR] = 0.5; v[LAR] = -0.5; v[RLP] = -0.9; v[LLP] = -0.5; v[HP] = 0.2; break;
      case 'recoil': v[RAP] = -1.8; v[LAP] = -1.6; v[RAR] = 0.2; v[LAR] = -0.2; v[HP] = -0.35; v[BP] = -0.12; break;
      case 'clap_ready': v[RAP] = -1.45; v[RAY] = -0.2; v[LAP] = -1.25; v[LAY] = 0.15; break;
      case 'clap': v[RAP] = -0.95; v[RAY] = -0.2; v[LAP] = -1.25; v[LAY] = 0.15; break;
      case 'talk': v[RAP] = -0.55 + 0.28 * S(t * 3.1); v[RAY] = -0.15 * S(t * 1.7); v[LAP] = -0.3 + 0.22 * S(t * 2.3 + 1); v[LAY] = 0.1; v[HP] = 0.07 * S(t * 4.2); v[HY] = 0.08 * S(t * 1.3); break;
      case 'wave': v[RAP] = -1.55 + 0.38 * S(t * 6); v[RAR] = 0.25; v[LAP] = -0.25; v[HP] = 0.05 * S(t * 6); break;
      case 'push': { const q = 0.22 * S(t * 5); v[RAP] = -1.4 + q; v[RAY] = -0.25; v[LAP] = -1.4 + q; v[LAY] = 0.25; v[HP] = 0.05; break; }
      case 'point': v[RAP] = -1.55; v[RAY] = -0.1; v[LAP] = 0.05; break;
      case 'reach': v[RAP] = -1.6; v[LAP] = -1.5; v[RAY] = -0.1; v[LAY] = 0.1; v[BP] = 0.12; v[HP] = 0.2; break;
      case 'boom': { const s = 0.03 * S(t * 1.1); v[RAP] = -2.7 + s; v[LAP] = -2.6 + s; v[RAR] = -0.1; v[LAR] = 0.1; v[HP] = -0.15; break; }
      case 'cross_arms': v[RAP] = -0.95; v[RAY] = -0.75; v[LAP] = -0.85; v[LAY] = 0.72; break;
      case 'drink': { const s = S(t * 0.8); v[RAP] = -1.55 - 0.4 * Math.max(0, s); v[RAY] = -0.45; v[HP] = -0.15 * Math.max(0, s); v[LAP] = -0.1; break; }
      case 'carry': v[RAP] = -0.95; v[RAY] = -0.25; v[LAP] = -0.95; v[LAY] = 0.25; break;
      case 'hands_hips': v[RAR] = 0.65; v[LAR] = -0.65; v[RAP] = -0.15; v[LAP] = -0.15; break;
      case 'laugh': v[HP] = -0.28 + 0.07 * S(t * 18); v[RAP] = -0.65; v[RAY] = -0.5; v[LAP] = -0.65; v[LAY] = 0.5; v[BP] = -0.05 + 0.03 * S(t * 18); break;
      case 'thumbs': v[RAP] = -1.35; v[RAR] = 0.15; v[HP] = 0.06 * S(t * 5); break;
      case 'write': v[RAP] = -0.95 + 0.05 * S(t * 9); v[RAY] = -0.3; v[LAP] = -1.05; v[LAY] = 0.35; v[HP] = 0.45; break;
    }
  }
  const LOWER = { sit: 0.22, sit_monitor: 0.22, sit_ground: 0.66, laugh_ground: 0.66, crouch: 0.13 };
  const FADE = { clap: 0.06, recoil: 0.12, jump: 0.12, arms_up: 0.18, chest_beat: 0.18, sit_ground: 0.35, laugh_ground: 0.35 };
  const a = new Array(N).fill(0), b = new Array(N).fill(0);
  // Pose le figurant : pose d'avant, pose actuelle (depuis since secondes), temps, regard (lacet, tangage en radians).
  const GROUNDED = p => !['sit', 'sit_monitor', 'sit_ground', 'laugh_ground', 'jump', 'crouch'].includes(p);
  const FREE = p => ['stand', 'walk', 'hands_hips', 'laugh'].includes(p);
  window.grounded = GROUNDED;
  window.posePlayer = function (P, prevPose, curPose, since, t, lookYaw = 0, lookPitch = 0, speed = 0, walkDist = 0) {
    let u = Math.min(1, Math.max(0, since / (FADE[curPose] ?? 0.3))); const w = u * u * (3 - 2 * u);
    pose(prevPose, t, a); pose(curPose, t, b);
    for (let i = 0; i < N; i++) a[i] = a[i] + (b[i] - a[i]) * w;
    // la marche : pas réglés sur la distance, ampleur sur la vitesse (comme FigurantRenderer)
    const m = GROUNDED(curPose) ? Math.min(1, Math.max(0, speed / 1.1)) : 0;
    if (m > 0.01) {
      const ph = walkDist * 2.7, leg = 0.8 * m * C(ph), arm = 0.55 * m * C(ph);
      a[RLP] += (leg - a[RLP]) * m; a[LLP] += (-leg - a[LLP]) * m;
      if (FREE(curPose)) { a[RAP] += (-arm - a[RAP]) * m; a[LAP] += (arm - a[LAP]) * m; }
      a[HP] += 0.03 * m * S(2 * ph);
    }
    const p = P.p, c = a[CROUCH];
    const set = (g, x, y, z) => { g.rotation.order = 'ZYX'; g.rotation.set(x, -y, -z); };
    set(p.head, a[HP] + lookPitch, a[HY] + lookYaw, a[HR]);
    set(p.body, a[BP] + 0.5 * c, a[BY], 0);
    set(p.rarm, a[RAP] + 0.4 * c, a[RAY], a[RAR]); set(p.larm, a[LAP] + 0.4 * c, a[LAY], a[LAR]);
    set(p.rleg, a[RLP], a[RLY], a[RLR]); set(p.lleg, a[LLP], a[LLY], a[LLR]);
    // l'accroupi : pivots déplacés comme dans le jeu (y vers le bas dans le jeu, vers le haut ici)
    p.head.position.y = (24 - 4.2 * c) / 16; p.body.position.y = (24 - 3.2 * c) / 16;
    p.rarm.position.y = p.larm.position.y = (22 - 3.2 * c) / 16;
    p.rleg.position.y = p.lleg.position.y = (12 - 0.2 * c) / 16;
    p.rleg.position.z = p.lleg.position.z = -(0.1 + 3.9 * c) / 16;
    P.lower.position.y = -((LOWER[prevPose] ?? 0) + ((LOWER[curPose] ?? 0) - (LOWER[prevPose] ?? 0)) * w);
  };
})();
