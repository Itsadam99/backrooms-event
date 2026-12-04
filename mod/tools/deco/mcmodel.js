// Lit un modèle Minecraft (pavés « elements », UV par face, rotation d'un pavé) et en fait un objet three.js.
// Mêmes conventions que le jeu : chaque face est vue de l'extérieur, non retournée ; 16 unités = 1 bloc.
// Utilisé par deco.html (le catalogue) et par l'animatique du tournage (le décor du plateau).
(function () {
  const CORNERS = { // haut-gauche, haut-droite, bas-droite, bas-gauche, vus de l'extérieur
    north: (f, t) => [[t[0], t[1], f[2]], [f[0], t[1], f[2]], [f[0], f[1], f[2]], [t[0], f[1], f[2]]],
    south: (f, t) => [[f[0], t[1], t[2]], [t[0], t[1], t[2]], [t[0], f[1], t[2]], [f[0], f[1], t[2]]],
    east: (f, t) => [[t[0], t[1], t[2]], [t[0], t[1], f[2]], [t[0], f[1], f[2]], [t[0], f[1], t[2]]],
    west: (f, t) => [[f[0], t[1], f[2]], [f[0], t[1], t[2]], [f[0], f[1], t[2]], [f[0], f[1], f[2]]],
    up: (f, t) => [[f[0], t[1], f[2]], [t[0], t[1], f[2]], [t[0], t[1], t[2]], [f[0], t[1], t[2]]],
    down: (f, t) => [[f[0], f[1], t[2]], [t[0], f[1], t[2]], [t[0], f[1], f[2]], [f[0], f[1], f[2]]],
  };
  function rotate(p, r) {
    if (!r || !r.angle) return p;
    const a = r.angle * Math.PI / 180, c = Math.cos(a), s = Math.sin(a), o = r.origin;
    let [x, y, z] = [p[0] - o[0], p[1] - o[1], p[2] - o[2]];
    if (r.axis === 'x') [y, z] = [y * c - z * s, y * s + z * c];
    else if (r.axis === 'y') [x, z] = [x * c + z * s, -x * s + z * c];
    else [x, y] = [x * c - y * s, x * s + y * c];
    return [x + o[0], y + o[1], z + o[2]];
  }
  // Un objet three.js : le modèle en blocs, centré sur (8, 0, 8) → origine, l'avant vers -z.
  window.mcModel = function (THREE, model, texture, opts = {}) {
    const pos = [], uv = [], idx = [];
    for (const el of model.elements) {
      for (const [face, fc] of Object.entries(el.faces)) {
        const pts = CORNERS[face](el.from, el.to).map(p => rotate(p, el.rotation));
        const [u0, v0, u1, v1] = fc.uv.map(v => v / 16);
        const tuv = [[u0, 1 - v0], [u1, 1 - v0], [u1, 1 - v1], [u0, 1 - v1]];
        const base = pos.length / 3;
        pts.forEach((p, i) => { pos.push((p[0] - 8) / 16, p[1] / 16, (p[2] - 8) / 16); uv.push(...tuv[i]); });
        idx.push(base, base + 3, base + 1, base + 1, base + 3, base + 2);
      }
    }
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
    g.setIndex(idx); g.computeVertexNormals();
    const m = new THREE.MeshLambertMaterial({ map: texture, alphaTest: 0.5, side: THREE.DoubleSide });
    if (opts.bright) { m.emissive = new THREE.Color(0xffffff); m.emissiveMap = texture; }
    return new THREE.Mesh(g, m);
  };
})();
