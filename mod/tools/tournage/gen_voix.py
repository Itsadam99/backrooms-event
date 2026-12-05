"""Les voix de la cinématique du tournage : synthèse vocale, puis le son d'un micro de caméscope.

    python gen_voix.py            # refait toutes les répliques
    python gen_voix.py coupez     # refait une seule réplique

Écrit src/main/resources/assets/takuma-backrooms/sounds/tournage/<réplique>.ogg et voix.json (la durée de chaque
réplique, que gen_plateau.py lit pour caler les sous-titres). Pour mettre une vraie voix à la place : enregistrer
la réplique, la passer en .ogg mono (ffmpeg -i ma_voix.wav -ac 1 -c:a libvorbis coupez.ogg), la poser au même
endroit sous le même nom, puis relancer `python gen_voix.py --durees` et `python gen_plateau.py`.

Voix : edge-tts (pip install edge-tts), voix neuronales françaises de Microsoft, en ligne. ffmpeg doit être dans le PATH.
"""
import json
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms', 'sounds', 'tournage')
RAW = os.path.join(HERE, 'voix_brutes')  # mp3 de la synthèse, hors dépôt

# réplique : (voix, débit, hauteur, texte, distance en mètres, effet). Le caméraman, c'est le joueur : sa voix est
# près du micro. Effets : « chute » (il tombe, sa voix s'éloigne), « level0 » (une grande pièce vide qui résonne).
LIGNES = {
    'moteur': ('fr-FR-RemyMultilingualNeural', '+0%', '+0Hz', 'Moteur !', 4, ''),
    'ca_tourne': ('fr-FR-HenriNeural', '-5%', '-4Hz', 'Ça tourne.', 0.3, ''),
    'sequence': ('fr-FR-YvesNeural', '+6%', '+4Hz', 'Séquence quatre, prise deux.', 1.5, ''),
    'action': ('fr-FR-RemyMultilingualNeural', '-8%', '+0Hz', 'Et... action !', 4, ''),
    'coupez': ('fr-FR-RemyMultilingualNeural', '+18%', '+12Hz', 'Coupez ! Coupez, coupez !', 4, ''),
    'enorme': ('fr-FR-YvesNeural', '+12%', '+10Hz', 'Énorme, le saut !', 6, ''),
    'peur': ('fr-BE-GerardNeural', '+8%', '+6Hz', "Il m'a vraiment fait peur, lui !", 6, ''),
    'genial': ('fr-FR-RemyMultilingualNeural', '+6%', '+6Hz', "C'était génial, franchement !", 3, ''),
    'recule': ('fr-FR-RemyMultilingualNeural', '+2%', '+0Hz', 'Recule un peu, je veux tout le conteneur dans le cadre.', 2, ''),
    'encore': ('fr-FR-RemyMultilingualNeural', '-6%', '+0Hz', 'Encore... encore un peu...', 1.8, ''),
    'attends': ('fr-FR-RemyMultilingualNeural', '+25%', '+22Hz', 'Hé ! Attention !', 1.0, ''),
    'chute': ('fr-FR-HenriNeural', '+22%', '+18Hz', 'Oh non ! Non non non !', 0.3, 'chute'),
    'allo': ('fr-FR-HenriNeural', '-8%', '-2Hz', 'Allô ?', 0.3, 'level0'),
    'quelquun': ('fr-FR-HenriNeural', '-10%', '-4Hz', "Il y a quelqu'un ?", 0.3, 'level0'),
}


def filtre(nom):
    """Coupe les blancs, puis le son d'un caméscope des années 90 : bande passante, un peu de pleurage de la
    cassette, et la distance (plus loin = plus sourd, plus d'écho de dehors, moins fort)."""
    _, _, _, _, dist, fx = LIGNES[nom]
    trim = ['silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.02', 'areverse',
            'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05', 'areverse']
    tape = ['vibrato=f=0.9:d=0.04']
    if fx == 'level0':
        return ','.join(trim + ['highpass=f=140', 'lowpass=f=5000', 'acompressor=threshold=-22dB:ratio=3',
                                'apad=pad_dur=1.6', 'aecho=0.8:0.85:110|230|370|520:0.42|0.3|0.2|0.12'] + tape + ['loudnorm=I=-19:TP=-2:LRA=9'])
    if fx == 'chute':
        return ','.join(trim + ['highpass=f=120', 'lowpass=f=5200', 'apad=pad_dur=1.4', 'aecho=0.8:0.7:90|180|300:0.4|0.28|0.16',
                                'afade=t=out:st=0.7:d=1.8'] + tape + ['loudnorm=I=-15:TP=-1.5:LRA=11'])
    lp = int(max(4000, 6300 - 500 * dist))
    wet = min(0.35, 0.06 + 0.05 * dist)
    return ','.join(trim + ['highpass=f=%d' % (110 if dist < 1 else 170), 'lowpass=f=%d' % lp,
                            'acompressor=threshold=-20dB:ratio=3:attack=5:release=80',
                            'aecho=0.8:0.6:35|75:%.2f|%.2f' % (wet, wet * 0.5), 'apad=pad_dur=0.25'] + tape +
                    ['loudnorm=I=%d:TP=-2:LRA=7' % round(-14 - 1.5 * dist)])


def duree(path):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-i', path], capture_output=True, text=True)
    for part in r.stderr.split('Duration: ')[1:]:
        h, m, s = part.split(',')[0].split(':')
        return round(int(h) * 3600 + int(m) * 60 + float(s), 2)
    return 0.0


def faire(nom):
    voix, debit, hauteur, texte = LIGNES[nom][:4]
    os.makedirs(RAW, exist_ok=True)
    mp3 = os.path.join(RAW, nom + '.mp3')
    subprocess.run([sys.executable, '-m', 'edge_tts', '--voice', voix, '--rate=' + debit, '--pitch=' + hauteur,
                    '--text', texte, '--write-media', mp3], check=True, capture_output=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', mp3, '-af', filtre(nom), '-ac', '1', '-ar', '44100',
                    '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, nom + '.ogg')], check=True)


def durees():
    d = {n: duree(os.path.join(OUT, n + '.ogg')) for n in LIGNES if os.path.exists(os.path.join(OUT, n + '.ogg'))}
    with open(os.path.join(HERE, 'voix.json'), 'w', encoding='utf-8') as f:
        json.dump(d, f, ensure_ascii=False, indent=1)
    return d


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    noms = [a for a in sys.argv[1:] if not a.startswith('--')]
    if '--durees' not in sys.argv:
        for n in noms or LIGNES:
            faire(n)
            print('voix :', n)
    for n, s in durees().items():
        print('%-10s %.2f s' % (n, s))
