const pages = {accueil:'Accueil',bases:'Les bases',objectifs:'Objectifs',niveaux:'Niveaux',addons:'Addons',session:'Déroulement',reglement:'Règlement',launcher:'Takuma Launcher',production:'Cahier des charges'};
const main = document.querySelector('main');
const drawer = document.querySelector('#drawer');
const toggle = document.querySelector('#toggle');
const shade = document.querySelector('#shade');
const LAUNCHER = 'https://gofile.io/d/iN5gQ9nb';
const label = value => '<div class="eyebrow"><b aria-hidden="true"></b>'+value+'</div>';
const button = (target,title) => '<a class="action" href="#'+target+'">'+title+'</a>';
const details = (name,body,open=false) => '<details'+(open?' open':'')+'><summary>'+name+'</summary><div class="answer">'+body+'</div></details>';
const rows = entries => entries.map(([name,body]) => details(name,'<p>'+body+'</p>')).join('');
const chapter = (title,section,description) => '<div class="chapter"><div class="wrap">'+label(section)+'<h1>'+title+'</h1><p>'+description+'</p></div></div>';
const sectionHead = (kicker,title,link,text) => '<div class="sectionhead"><div>'+label(kicker)+'<h2>'+title+'</h2></div>'+(link?'<a class="textlink" href="#'+link+'">'+text+'</a>':'')+'</div>';
const table = (head,body) => '<div class="tablewrap"><table><thead><tr>'+head.map(h=>'<th scope="col">'+h+'</th>').join('')+'</tr></thead><tbody>'+body.map(r=>'<tr>'+r.map((c,i)=>i?'<td>'+c+'</td>':'<th scope="row">'+c+'</th>').join('')+'</tr>').join('')+'</tbody></table></div>';
const thumb = l => '<div class="photo swatch '+l.swatch+'" aria-hidden="true"><span class="rec">● REC</span><span class="stamp">'+l.code.toUpperCase()+'</span></div>';
const levelBody = l => '<dl class="gamemeta"><div><dt>Niveau</dt><dd>'+l.code+'</dd></div><div><dt>Énigme</dt><dd>'+l.tag+'</dd></div><div><dt>Rôles clés</dt><dd>'+l.roles+'</dd></div></dl><h3>Le but</h3><p>'+l.goal+'</p><h3>L’énigme</h3><p>'+l.puzzle+'</p><h3>Ce qui bloque</h3><p>'+l.blocker+'</p><h3>Dangers</h3><p>'+l.danger+'</p><h3>Ce qu’on y trouve</h3><p>'+l.reward+'</p><p class="tip"><b>Conseil</b> '+l.tip+'</p>';
const credit = '<p class="credit">L’événement utilise le mod <a href="'+event.mod.url+'" target="_blank" rel="noopener">'+event.mod.name+'</a> de '+event.mod.author+' ('+event.mod.version+', licence '+event.mod.license+'). Les addons et ce guide sont réalisés par l’équipe Takuma, qui n’est pas l’auteur du mod.</p>';

function home(){
  const cards=levels.slice(0,3).map((l,i)=>'<a class="card" href="#niveaux/'+l.id+'">'+thumb(l)+'<div class="cardbody"><small>'+l.code+' · '+l.tag+'</small><h3>'+l.name+'</h3><p>'+l.intro+'</p></div></a>').join('');
  return '<section class="hero"><div class="vhs" aria-hidden="true"><span class="rec">● REC</span><span class="clock" id="clock">00:00:00</span><span class="date">LEVEL 0 · SP 01:12</span></div><div class="wrap hero-inner">'+label('Minecraft Java · Événement horreur')+'<h1>Back<br><em>rooms</em></h1><p>Quatre joueurs, quatre rôles, une seule vie. Tout le monde peut sortir. Personne n’y arrive seul.</p>'+button('bases','Comprendre la partie')+'</div></section>'+
  '<section class="facts" aria-label="Format de la partie"><div class="wrap facts-inner"><div class="fact"><span>Joueurs</span><strong>'+event.players+' <i>joueurs</i></strong></div><div class="fact"><span>Escouades</span><strong>'+event.squad+' <i>joueurs</i></strong></div><div class="fact"><span>Durée</span><strong>'+event.duration+'</strong></div><a class="textlink" href="#launcher">Préparer son PC</a></div></section>'+
  '<div class="wrap block">'+sectionHead('Le principe','Sors vivant','objectifs','Objectifs et titres')+'<div class="cards why">'+goal.why.slice(0,3).map(([t,d],i)=>'<a class="card" href="#objectifs"><div class="cardbody"><small>0'+(i+1)+'</small><h3>'+t+'</h3><p>'+d+'</p></div></a>').join('')+'</div></div>'+
  '<div class="wrap block">'+sectionHead('Le parcours','Les niveaux','niveaux','Les six niveaux')+'<div class="cards">'+cards+'</div></div>'+
  '<section class="darkblock"><div class="wrap">'+sectionHead('Ce qui vous attend','Les anomalies','niveaux','Voir les niveaux')+'<p>La régie et les addons déclenchent des événements pendant la partie. Certains font juste peur. D’autres essaient de séparer votre escouade.</p><div class="eventlinks">'+anomalies.slice(0,3).map(([n,src])=>'<a href="#niveaux/anomalies"><small>'+src+'</small><strong>'+n+'</strong></a>').join('')+'</div></div></section>'+
  '<div class="wrap block">'+sectionHead('Avant le noclip','Préparer sa partie')+'<div class="indexlinks"><a href="#objectifs"><strong>Pourquoi jouer</strong><span>Rôles, score, une seule vie et récompenses</span></a><a href="#launcher"><strong>Le Takuma Launcher</strong><span>Profil Fabric, voix et réglages graphiques</span></a><a href="#production"><strong>Le cahier des charges</strong><span>Addons, niveaux, régie et recette</span></a></div>'+credit+'</div>';
}
function basicsPage(){
  return chapter('Les bases','Comprendre la partie','Le principe, le score et les mots à connaître avant de traverser le mur.')+
  '<div class="wrap article"><h2>Une partie en cinq étapes</h2><ol class="steps">'+basics.map(([n,d])=>'<li><strong>'+n+'</strong><span>'+d+'</span></li>').join('')+'</ol>'+
  '<h2>Le parcours</h2><p>Les niveaux s’enchaînent toujours dans le même ordre. Chacun est verrouillé par une énigme : tant qu’elle n’est pas résolue, l’escouade reste coincée.</p>'+
  table(['Ordre','Niveau','Énigme','Rôles clés'],levels.map((l,i)=>[String(i+1),'<a href="#niveaux/'+l.id+'">'+l.code+' · '+l.name+'</a>',l.tag,l.roles]))+
  '<h2>Comment on gagne</h2><p>On ne gagne pas contre les autres : on sort vivant, ou pas. Chaque joueur repart avec des titres selon ce qu’il a vécu. Le détail est sur la page <a class="textlink" href="#objectifs">Objectifs</a>.</p>'+
  table(['Titre','Comment l’obtenir'],score.map(([a,b])=>[a,b]))+
  '<h2>Lexique</h2><div class="accordions">'+rows(glossary)+'</div><h2>Questions fréquentes</h2><div class="accordions">'+rows(faq)+'</div></div>';
}
function objectivesPage(){
  return chapter('Objectifs','Pourquoi jouer, pourquoi en escouade',goal.pitch)+
  '<div class="wrap article"><h2>Le principe</h2><ol class="steps">'+goal.why.map(([t,d])=>'<li><strong>'+t+'</strong><span>'+d+'</span></li>').join('')+'</ol>'+
  '<h2>Quatre rôles, aucun en double</h2><p>Chaque joueur reçoit un rôle et l’outil qui va avec. Les énigmes sont construites pour qu’aucun joueur ne puisse les résoudre seul : il faut se répartir dans le niveau et se parler.</p>'+
  '<div class="addongrid">'+roles.map(x=>'<article class="addon"><small>'+x.tool+'</small><h3>'+x.name+'</h3><p>'+x.body+'</p></article>').join('')+'</div>'+
  '<h2>Les titres</h2><p>Pas de points, pas de classement. À la fin, chaque joueur repart avec un ou plusieurs titres selon ce qu’il a vécu.</p>'+
  table(['Titre','Comment l’obtenir','À savoir'],score)+
  '<h2>Une seule vie</h2><div class="accordions">'+rows(rules.filter(([n])=>/Une seule vie|Skinwalker/.test(n)))+'</div>'+
  '<h2>Alliances et trahisons</h2><p>Toutes les escouades jouent dans les mêmes niveaux en même temps. Tu trouveras des morceaux de clé aux couleurs des autres, et ils auront les tiens. Les fusibles du Level 1 sont rares, la légende du Level 324 est coupée en deux. Sur la fréquence commune, on peut s’aider, échanger, promettre, bluffer ou trahir. Le combat est autorisé, mais tuer quelqu’un te marque pendant dix minutes.</p>'+
  '<h2>Les récompenses</h2>'+table(['Pour qui','Quoi'],rewards)+'</div>';
}
function levelsPage(selected){
  const items=levels.map((l,i)=>'<div class="gameitem" id="fiche-'+l.id+'">'+details('<small>Étape '+(i+1)+' · '+l.tag+'</small>'+l.code+' · '+l.name,levelBody(l),l.id===selected)+'</div>').join('');
  return chapter('Les niveaux','Du Level 0 à la sortie','Six niveaux tirés du mod, chacun verrouillé par une énigme d’escouade. Chaque énigme révèle des morceaux de clé, pas toujours les tiens.')+
  '<div class="wrap article"><div class="accordions">'+items+'</div><h2 id="fiche-anomalies">Les anomalies</h2><p>Elles se déclenchent selon la graine de la session ou à la main par la régie. Aucune ne retire de points directement, mais elles séparent les escouades, et une escouade séparée bloque plus vite.</p><div class="accordions">'+anomalies.map(([n,s,d])=>details('<small>'+s+'</small>'+n,'<p>'+d+'</p>')).join('')+'</div></div>';
}
function addonsPage(){
  return chapter('Les addons','Créés par Takuma','Le mod fournit les niveaux, les effets de caméra et le Skinwalker. Les addons Takuma transforment l’exploration en événement en équipe, avec un score.')+
  '<div class="wrap article"><div class="addongrid">'+addons.map(a=>'<article class="addon"><small>'+a.kind+'</small><h3>'+a.name+'</h3><p>'+a.body+'</p></article>').join('')+'</div>'+credit+'</div>';
}
function schedulePage(){
  return chapter('Le déroulement','Du briefing à la fermeture','Environ deux heures de jeu libre, encadrées par le briefing, une pause et le débrief. Chaque escouade avance à son rythme, jusqu’à la fermeture des Backrooms.')+
  '<div class="wrap article"><div class="timeline">'+phases.map(([n,t,d])=>'<section><div class="time">'+t+'</div><div><h2>'+n+'</h2><p>'+d+'</p></div></section>').join('')+'</div></div>';
}
function infoPage(id){
  const info={
    reglement:['Le règlement','Guide du joueur','Les mêmes règles pour toutes les escouades, du briefing à la sortie.',rules],
    launcher:['Takuma Launcher','Accès à l’événement','Le profil Backrooms installe tout ce qu’il faut. Prends cinq minutes pour vérifier ton PC et ton micro avant le jour J.',launchSteps]
  }[id];
  const download=id==='launcher'?'<section class="download-box"><a class="action" href="'+LAUNCHER+'" target="_blank" rel="noopener">Télécharger le Takuma Launcher</a><span>Windows · Le profil Backrooms sera ajouté à l’ouverture des inscriptions</span></section>':'';
  return chapter(...info.slice(0,3))+'<div class="wrap article">'+download+'<div class="accordions">'+info[3].map(([n,b],i)=>details(n,'<p>'+b+'</p>',i===0)).join('')+'</div></div>';
}
function cdcPage(){
  const extra={
    addonsTable:table(['Addon','Type','Rôle'],addons.map(a=>[a.name,a.kind,a.body])),
    levelsTable:table(['Niveau','Énigme','Rôles','Ce qui bloque'],levels.map(l=>[l.code+' · '+l.name,l.puzzle,l.roles,l.blocker])),
    scoreTable:table(['Titre','Comment l’obtenir','À savoir'],score)
  };
  return chapter('Cahier des charges','Guide de production','Ce que l’équipe Takuma doit préparer, développer et tester avant d’ouvrir l’événement Backrooms.')+
  '<div class="wrap article cdc"><nav class="toc" aria-label="Sommaire du cahier des charges">'+cdc.map((c,i)=>'<a href="#production/s'+i+'">'+c.title+'</a>').join('')+'</nav>'+
  cdc.map((c,i)=>'<section id="fiche-s'+i+'"><h2>'+c.title+'</h2>'+(c.intro?'<p>'+c.intro+'</p>':'')+(c.table?table(c.table.head,c.table.rows):'')+(c.addonsTable?extra.addonsTable:'')+(c.levelsTable?extra.levelsTable:'')+(c.scoreTable?extra.scoreTable:'')+(c.list?'<ul>'+c.list.map(l=>'<li>'+l+'</li>').join('')+'</ul>':'')+'</section>').join('')+'</div>';
}
function setMenu(open){
  drawer.hidden=!open; shade.hidden=!open;
  toggle.setAttribute('aria-expanded',String(open));
  toggle.setAttribute('aria-label',open?'Fermer le sommaire':'Ouvrir le sommaire');
}
toggle.onclick=()=>setMenu(drawer.hidden);
shade.onclick=()=>{setMenu(false);toggle.focus()};
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!drawer.hidden){setMenu(false);toggle.focus()}});
document.querySelector('#menulinks').innerHTML=Object.entries(pages).map(([id,n])=>'<a href="#'+id+'">'+n+'</a>').join('');
drawer.onclick=e=>{if(e.target.closest('a'))setMenu(false)};
let started=Date.now();
setInterval(()=>{const c=document.getElementById('clock');if(!c)return;const s=Math.floor((Date.now()-started)/1000);c.textContent=[s/3600,s/60%60,s%60].map(v=>String(Math.floor(v)).padStart(2,'0')).join(':')},1000);
function render(){
  const [requested,detail]=location.hash.slice(1).split('/');
  if(requested==='contenu'){main.focus();return}
  const page=Object.hasOwn(pages,requested)?requested:'accueil';
  setMenu(false);
  main.innerHTML=page==='accueil'?home():page==='bases'?basicsPage():page==='objectifs'?objectivesPage():page==='niveaux'?levelsPage(detail):page==='addons'?addonsPage():page==='session'?schedulePage():page==='production'?cdcPage():infoPage(page);
  document.title=pages[page]+' · Backrooms | Takuma';
  document.querySelectorAll('header a, #drawer a').forEach(a=>{if(a.hash==='#'+page)a.setAttribute('aria-current','page');else a.removeAttribute('aria-current')});
  const target=detail&&document.getElementById('fiche-'+detail);
  if(target)target.scrollIntoView();else window.scrollTo(0,0);
}
window.addEventListener('hashchange',()=>{render();main.focus({preventScroll:true})});
document.querySelector('#paper').innerHTML='<h1>Takuma · Backrooms</h1><p>Guide de l’événement Minecraft · '+event.players+' joueurs · Escouades de '+event.squad+' · '+event.duration+'</p>'+[
  ['Les bases',basics],['Objectifs',goal.why],['Rôles',roles.map(x=>[x.name+' · '+x.tool,x.body])],['Titres',score.map(([a,b,c])=>[a,b+' '+c])],['Récompenses',rewards],['Lexique',glossary],['Questions fréquentes',faq],['Accès',launchSteps],['Déroulement',phases.map(([n,t,d])=>[n+' · '+t,d])],['Règlement',rules],
  ['Niveaux',levels.map(l=>[l.code+' · '+l.name+' · '+l.tag,l.goal+' Énigme : '+l.puzzle+' Ce qui bloque : '+l.blocker+' Récompense : '+l.reward])],['Anomalies',anomalies.map(([n,s,d])=>[n+' · '+s,d])],['Addons',addons.map(a=>[a.name+' · '+a.kind,a.body])],
  ['Cahier des charges',cdc.map(c=>[c.title,[c.intro,c.table?c.table.rows.map(r=>r.join(' : ')).join('. ')+'.':'',c.list?c.list.join(' '):''].filter(Boolean).join(' ')])]
].map(([title,items])=>'<h2>'+title+'</h2>'+items.map(([n,b])=>'<div><h3>'+n+'</h3><p>'+b+'</p></div>').join('')).join('')+credit;
document.querySelector('#print').onclick=()=>window.print();
render();
