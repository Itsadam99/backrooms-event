/* Renderer for the desktop launcher. All account/game operations stay in Electron. */
(() => {
  'use strict';
  const $ = selector => document.querySelector(selector);
  const all = selector => document.querySelectorAll(selector);
  const bridge = window.TakumaPreviewBridge || (typeof require === 'function' ? require('electron').ipcRenderer : null);
  const state = { username:null, checking:true, authenticating:false, busy:false, running:false, launchError:false, saving:false, dirty:false, page:'home', settings:{ram:4,width:1280,height:720,fullscreen:false}, info:null, maj:null, majProgres:0, profile:'uhc' };
  try { if(localStorage.getItem('takuma-profile')==='backrooms') state.profile='backrooms'; } catch(_) {}
  let toastTimer;
  const iconLibrary = window.lucide || (typeof require === 'function' ? require('./ui/vendor/lucide.min.js') : null);
  const icons = () => iconLibrary?.createIcons();
  const setText = (selector,value) => { $(selector).textContent = value; };
  const errorText = error => String(error?.message || error || 'Cette action n’a pas pu être effectuée.').replace(/^Error invoking remote method '[^']+':\s*(Error:\s*)?/, '');
  function notify(message) { clearTimeout(toastTimer); $('#toast span').textContent=message; $('#toast').hidden=false; toastTimer=setTimeout(()=>$('#toast').hidden=true,4200); }
  function send(channel) { if(!bridge) return notify('Ouvrez Takuma depuis votre launcher pour utiliser cette action.'); bridge.send(channel); }
  function showPage(page) {
    if(!['home','discover','news','settings','help'].includes(page)) return;
    state.page=page;
    all('.page').forEach(node=>node.hidden=node.id!=='page-'+page);
    all('.rail-link[data-page]').forEach(node=>{const active=node.dataset.page===page;node.classList.toggle('active',active);if(active)node.setAttribute('aria-current','page');else node.removeAttribute('aria-current');});
    if(page==='settings'&&!state.dirty) fillSettings();
    $('.page:not([hidden])').scrollTop=0;
  }
  function showDialog(dialog) { all('dialog[open]').forEach(open=>open.close()); if(!dialog.open)dialog.showModal(); }
  function renderAccount() {
    const connected=!!state.username;
    all('[data-username]').forEach(node=>node.textContent=state.username || (node.closest('.play-account')?'Mon compte':'Invité'));
    all('[data-avatar-letter]').forEach(node=>node.textContent=connected?state.username.slice(0,1).toUpperCase():'T');
    $('#account-connected').hidden=!connected; $('#account-guest').hidden=connected;
    setText('#account-title', connected?'Votre compte.':'Bienvenue sur Takuma.');
    setText('#account-description',connected?'Ce compte sera utilisé pour lancer Minecraft.':'Connectez votre compte Microsoft pour retrouver Minecraft et lancer votre prochaine partie.');
    $('#btn-login').disabled=state.authenticating||state.checking;
    setText('#login-label',state.authenticating||state.checking?'Connexion en cours…':'Continuer avec Microsoft');
    $('#btn-logout-settings').disabled=state.busy;
    $('#rail-logout').disabled=!connected||state.busy;
    $('#rail-presence').classList.toggle('connected',connected);
    $('#rail-presence').setAttribute('aria-label',connected?'Connecté':'Déconnecté');
    renderPlay();
  }
  function updateAvatar() {
    const username=state.username;
    all('[data-avatar]').forEach(img=>{
      img.hidden=true;img.removeAttribute('src');
      if(!username || window.TakumaPreviewBridge) return;
      img.onload=()=>{if(state.username===username)img.hidden=false;};img.onerror=()=>img.hidden=true;
      img.src='https://skinmc.net/api/v1/face/username/'+encodeURIComponent(username)+'/64';
    });
  }
  function renderPlay() {
    const checking=state.checking||state.authenticating;
    // Une mise à jour (launcher ou jeu) passe avant tout : le bouton Jouer devient « Mettre à jour ».
    const telechargement=state.maj==='launcher-telechargement';
    const majDispo=!state.running&&!state.busy&&(state.maj==='launcher'||(state.maj==='pack'&&state.profile==='uhc'));
    const disabled=telechargement||(!majDispo&&(checking||state.busy||state.running));
    $('#btn-play').disabled=disabled;
    $('#launch-status').hidden=!(state.busy||state.launchError);
    $('#btn-play').classList.toggle('busy',telechargement||(state.busy&&!state.running&&!state.launchError));
    setText('#play-label',telechargement?'Mise à jour… '+state.majProgres+' %':majDispo?'Mettre à jour':state.running?'Jeu en cours':state.busy?(state.launchError?'Échec du lancement':'Préparation…'):checking?'Connexion…':state.username?(state.launchError?'Réessayer':state.profile==='backrooms'?'Entrer':'Jouer'):'Se connecter');
    const iconName=telechargement?'loader-circle':majDispo?'download':state.launchError?'triangle-alert':state.busy&&!state.running?'loader-circle':state.running?'check':'play';
    const previous=$('#btn-play svg, #btn-play i');
    if(previous?.getAttribute('data-lucide')!==iconName){const icon=document.createElement('i');icon.dataset.lucide=iconName;previous?.replaceWith(icon);icons();}
    if(!state.busy&&!state.running&&!state.launchError) status('');
  }
  // Choix du jeu : Takuma UHC (chargeur Takuma) ou l'event Backrooms (Fabric 1.20.1, dossier séparé).
  function applyProfile(profile) {
    state.profile=profile==='backrooms'?'backrooms':'uhc';
    const br=state.profile==='backrooms';
    document.body.dataset.profile=state.profile;
    all('[data-profile]').forEach(node=>node.setAttribute('aria-checked',String(node.dataset.profile===state.profile)));
    setText('#welcome-label',br?'PROCHAIN EVENT':'BIENVENUE SUR');
    setText('#home-title',br?'Backrooms':'Takuma');
    $('#br-pitch').hidden=!br;
    $('.br-stories').hidden=!br; $('.uhc-stories').hidden=br;
    try { localStorage.setItem('takuma-profile',state.profile); } catch(_) {}
    renderPlay();
  }
  const clockStart=Date.now();
  setInterval(()=>{ if(state.profile!=='backrooms') return; const t=Math.floor((Date.now()-clockStart)/1000); setText('#br-clock',[t/3600,t/60%60,t%60].map(v=>String(Math.floor(v)).padStart(2,'0')).join(':')); },1000);
  function status(message,kind='') {setText('#launch-status-text',message);$('#launch-status').className='launch-status'+(kind?' '+kind:'');}
  function progress(value,visible) {
    const track=$('#download-track');track.hidden=!visible;
    const determinate=Number.isFinite(value);track.classList.toggle('indeterminate',!determinate);
    if(determinate){const percent=Math.max(0,Math.min(100,value));track.setAttribute('aria-valuenow',String(percent));track.setAttribute('aria-valuemin','0');track.setAttribute('aria-valuemax','100');$('#download-fill').style.width=percent+'%';}
    else {track.removeAttribute('aria-valuenow');$('#download-fill').style.width='';}
  }
  function onGameStatus(message) {
    const text=String(message||'');
    if(/erreur/i.test(text)){state.busy=true;state.running=false;state.launchError=true;progress(null,false);renderAccount();status('Le jeu n’a pas pu démarrer. Fin de la préparation…','error');return;}
    state.launchError=false;state.running=/jeu lanc[ée]/i.test(text);state.busy=!state.running;
    renderAccount();status(state.running?'Minecraft est lancé. Bonne partie !':text,state.running?'ready':'');
    const match=text.match(/(\d+(?:[.,]\d+)?)\s*%/);progress(match?Number(match[1].replace(',','.')):null,!state.running);
  }
  function updateRam() {const input=$('#ramInput');const value=Number(input.value);setText('#ramDisplay',value+' Go');input.style.setProperty('--range-fill',100*(value-Number(input.min))/Math.max(1,Number(input.max)-Number(input.min))+'%');}
  function fillSettings() {const settings=state.settings;$('#ramInput').value=settings.ram;$('#widthInput').value=settings.width;$('#heightInput').value=settings.height;$('#fullscreenInput').checked=settings.fullscreen;updateRam();}
  const articles={
    jjk:{image:'news1.png',category:'NOUVEAU MODE',title:'Jujutsu Kaisen UHC',paragraphs:['Le nouveau mode de Takuma : chaque joueur reçoit un rôle de Jujutsu Kaisen, avec ses techniques maudites, son Extension du territoire et ses alliés.','Exorcistes, Fléaux et rôles solitaires s’affrontent jusqu’au dernier camp debout. Lancez une partie depuis le lobby.']},
    lobby:{image:'news2.png',category:'LE LOBBY',title:'Nouveau lobby',paragraphs:['Le lobby du mode Jujutsu Kaisen fait peau neuve : tous les menus sont redessinés, la Navigation vous mène partout en un clic.','La Lootbox arrive avec ses trois boîtes et ses tunnels, et l’Arène vous attend pour vous entraîner entre deux parties.']},
    universe:{image:'news1.png',category:'L’UNIVERS TAKUMA',title:'Bienvenue sur Takuma.',paragraphs:['Takuma rassemble Minecraft et son client dans un même launcher pour retrouver votre univers UHC. Connectez votre compte Microsoft et lancez le jeu depuis l’accueil.','Le launcher prépare les fichiers nécessaires et Java automatiquement. Vos réglages de mémoire et d’affichage restent disponibles dans les paramètres.']},
    modules:{image:'news2.png',category:'LE CLIENT',title:'Vos réglages. Votre jeu.',paragraphs:['En jeu, appuyez sur Maj droite pour ouvrir le menu Takuma. Activez vos modules, ajustez leurs options et retrouvez vos profils dans une même interface.','FPS, coordonnées, touches, armure ou effets de potion : choisissez les informations utiles à votre partie. L’éditeur de HUD permet de placer les éléments à l’écran.']},
    'br-guide':{image:'ressource/backrooms/card-guide.jpg',category:'L’EVENT BACKROOMS',title:'Sors vivant.',paragraphs:['Tout le monde peut sortir des Backrooms, mais personne n’y arrive seul : la clé de la porte est éclatée entre les escouades. Échange, négocie, allie-toi… ou trahis.','Le profil Backrooms installe tout seul Minecraft 1.20.1, Fabric et les mods de l’event, dans un dossier séparé de ton profil Takuma UHC.']},
    'br-roles':{image:'ressource/backrooms/card-roles.jpg',category:'L’ESCOUADE',title:'Quatre rôles, aucun en double.',paragraphs:['Le caméraman voit à travers le caméscope ce que l’œil ne voit pas. L’opérateur radio capte les fréquences cachées. Le cartographe lit la carte et les plans. L’électricien ouvre les boîtiers et porte les batteries.','Aucune énigme ne se résout seul : répartissez-vous dans le niveau et parlez-vous.']},
    'br-life':{image:'ressource/backrooms/card-life.jpg',category:'LA RÈGLE',title:'Une seule vie.',paragraphs:['Une mort, et tu passes en fantôme jusqu’à la fin. Ton outil est perdu pour ton escouade.','Sauf si c’est le Skinwalker : il t’enferme et prend ta place. N’importe quel joueur a cinq minutes pour démasquer l’imposteur et te libérer.']},
    identity:{image:'news3.png',category:'LE VESTIAIRE',title:'Faites place à votre style.',paragraphs:['Le vestiaire est accessible dans le menu du jeu et depuis l’onglet Cosmétiques du menu Takuma. Prévisualisez vos cosmétiques et choisissez ceux que vous voulez porter.','Votre sélection est conservée dans votre client. Le partage de votre apparence avec les autres joueurs dépend de la prise en charge du serveur.']}
  };
  function openArticle(id) {
    const article=id==='client'?{image:'news3.png',category:'VOTRE INSTALLATION',title:'Takuma Client',paragraphs:['Takuma '+(state.info?.clientVersion||'21.1.228.1')+'.','Java 21 et les fichiers du client sont préparés automatiquement au lancement. Vous pouvez régler la mémoire et l’affichage dans les paramètres.']}:articles[id];
    if(!article)return;
    // Resolve from the stylesheet so native and generated preview paths stay identical.
    const stylesheet=$('link[href$="ui/launcher.css"]').href;
    $('#article-image').src=new URL('../'+article.image,stylesheet).href;
    setText('#article-category',article.category);setText('#article-title',article.title);$('#article-content').replaceChildren(...article.paragraphs.map(text=>{const p=document.createElement('p');p.textContent=text;return p;}));showDialog($('#article-dialog'));
  }
  async function openCommunity() {
    try {
      const result=bridge?await bridge.invoke('open-community'):{opened:false};
      if(result?.opened)return;
      setText('#community-title','Retrouvez la communauté.');
      setText('#community-description','Le lien d’invitation Discord n’est pas encore disponible.');
      showDialog($('#community-dialog'));
    }catch(error){notify(errorText(error));}
  }
  document.addEventListener('click',async event=>{
    const button=event.target.closest('button');if(!button||button.disabled)return;
    if(button.dataset.page)showPage(button.dataset.page);
    if(button.hasAttribute('data-account'))showDialog($('#account-dialog'));
    if(button.dataset.article)openArticle(button.dataset.article);
    if(button.hasAttribute('data-community'))await openCommunity();
    if(button.hasAttribute('data-close-dialog'))button.closest('dialog').close();
    if(button.dataset.profile&&!state.busy&&!state.running)applyProfile(button.dataset.profile);
    if(button.hasAttribute('data-open-folder')){try{if(!bridge)throw new Error('Cette action est disponible dans le launcher.');await bridge.invoke('open-game-folder',state.profile);}catch(error){notify(errorText(error));}}
  });
  for(const [id,channel] of [['btn-minimize','window-minimize'],['btn-maximize','window-toggle-maximize'],['btn-close','window-close']])$('#'+id).addEventListener('click',()=>send(channel));
  $('#ramInput').addEventListener('input',updateRam);
  $('#settings-form').addEventListener('input',()=>{state.dirty=true;setText('#settings-feedback','Modifications non enregistrées.');$('#settings-error').hidden=true;});
  $('#settings-form').addEventListener('submit',async event=>{
    event.preventDefault();if(state.saving||!$('#settings-form').reportValidity())return;
    const settings={ram:Number($('#ramInput').value),width:Number($('#widthInput').value),height:Number($('#heightInput').value),fullscreen:$('#fullscreenInput').checked};
    state.saving=true;$('#btn-save-settings').disabled=true;setText('#btn-save-settings','Enregistrement…');$('#settings-error').hidden=true;
    all('#settings-form input').forEach(input=>input.disabled=true);
    try {if(!bridge)throw new Error('Cette action est disponible dans le launcher.');state.settings=await bridge.invoke('save-settings',settings);state.dirty=false;setText('#settings-feedback','Réglages enregistrés pour le prochain lancement.');notify('Vos réglages ont été enregistrés.');}
    catch(error){setText('#settings-error',errorText(error));$('#settings-error').hidden=false;setText('#settings-feedback','Les réglages précédents sont conservés.');}
    finally{state.saving=false;all('#settings-form input').forEach(input=>input.disabled=false);$('#btn-save-settings').disabled=false;setText('#btn-save-settings','Enregistrer');}
  });
  $('#btn-login').addEventListener('click',()=>{if(state.authenticating)return;state.authenticating=true;$('#login-error').hidden=true;renderAccount();send('start-login');});
  $('#btn-play').addEventListener('click',()=>{
    if(state.maj==='launcher'){status('Installation de la mise à jour…');send('install-update');return;}
    if(state.maj==='pack'&&!state.busy&&!state.running){state.launchError=false;state.busy=true;renderAccount();status('Mise à jour du jeu…');progress(null,true);send('update-pack');return;}
    if(!state.username){showDialog($('#account-dialog'));return;}if(state.busy||state.running)return;state.launchError=false;state.busy=true;renderAccount();status(state.profile==='backrooms'?'Ouverture des Backrooms…':'Préparation de votre partie…');progress(null,true);if(!bridge)return notify('Ouvrez Takuma depuis votre launcher pour utiliser cette action.');bridge.send('launch-game',state.profile);});
  function logout(){if(state.busy||!state.username)return;$('#btn-logout-settings').disabled=true;$('#rail-logout').disabled=true;send('logout');}
  $('#btn-logout-settings').addEventListener('click',logout);
  $('#rail-logout').addEventListener('click',logout);
  all('dialog').forEach(dialog=>dialog.addEventListener('click',event=>{if(event.target!==dialog)return;const r=dialog.getBoundingClientRect();if(event.clientX<r.left||event.clientX>r.right||event.clientY<r.top||event.clientY>r.bottom)dialog.close();}));
  if(bridge){
    bridge.on('auto-login-start',()=>{state.checking=true;renderAccount();});
    bridge.on('login-success',(_event,name)=>{state.username=String(name);state.checking=false;state.authenticating=false;$('#login-error').hidden=true;updateAvatar();renderAccount();if($('#account-dialog').open)$('#account-dialog').close();});
    bridge.on('login-error',()=>{const attempted=state.authenticating;state.checking=false;state.authenticating=false;renderAccount();if(attempted){setText('#login-error','La connexion n’a pas abouti. Réessayez avec votre compte Microsoft.');$('#login-error').hidden=false;}});
    bridge.on('force-logout',()=>{state.username=null;state.checking=false;state.authenticating=false;state.launchError=false;updateAvatar();renderAccount();$('#btn-logout-settings').disabled=false;});
    bridge.on('game-status',(_event,message)=>onGameStatus(message));
    bridge.on('game-closed',()=>{state.busy=false;state.running=false;progress(null,false);renderAccount();if(state.launchError)status('Le jeu n’a pas pu démarrer. Vous pouvez réessayer.','error');});
    bridge.on('window-maximized',(_event,maximized)=>{$('#btn-maximize').setAttribute('aria-label',maximized?'Restaurer la fenêtre':'Agrandir');$('#btn-maximize').innerHTML='<i data-lucide="'+(maximized?'copy':'square')+'"></i>';icons();});
    const verifierMaj=()=>bridge.invoke('check-updates').then(r=>{if(!r)return;if(r.launcher==='ready')state.maj='launcher';else if(r.launcher==='downloading')state.maj='launcher-telechargement';else state.maj=r.pack?'pack':null;renderPlay();}).catch(()=>{});
    bridge.on('pack-updated',()=>{state.busy=false;state.maj=null;progress(null,false);renderAccount();status('Le jeu est à jour. Bonne partie !','ready');});
    bridge.on('pack-update-error',(_event,message)=>{state.busy=false;progress(null,false);renderAccount();status(String(message||'La mise à jour n’a pas pu aboutir.'),'error');});
    bridge.on('game-closed',()=>verifierMaj());
    setTimeout(verifierMaj,1500);
    bridge.on('launcher-update-status',(_event,update)=>{if(!update)return;
      if(update.state==='available'||update.state==='downloading'){state.maj='launcher-telechargement';state.majProgres=Number(update.progress)||0;renderPlay();}
      else if(update.state==='ready'){state.maj='launcher';renderPlay();}setText('#updater-status',update.state==='current'?'Launcher à jour':update.state==='error'?'Vérification des mises à jour indisponible.':String(update.message||''));});
    Promise.allSettled([bridge.invoke('get-launcher-info'),bridge.invoke('get-settings')]).then(([info,settings])=>{
      if(info.status==='fulfilled'){state.info=info.value;setText('#launcher-version','v'+info.value.version);all('[data-minecraft-version]').forEach(node=>node.textContent=info.value.minecraftVersion);$('#ramInput').max=Math.max(2,Number(info.value.maxRam)||2);setText('#ram-max-label',$('#ramInput').max+' Go');setText('#ram-system-label','Mémoire totale de votre ordinateur');}
      if(settings.status==='fulfilled'){state.settings=settings.value;if(!state.dirty)fillSettings();}else notify('Vos réglages n’ont pas pu être chargés.');
    });
  }else{state.checking=false;status('Ouvrez cette interface depuis Takuma Launcher.');}
  applyProfile(state.profile);renderAccount();icons();
})();
