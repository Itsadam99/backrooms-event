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

# réplique : (voix, débit, hauteur, texte). Le caméraman, c'est le joueur : sa voix est près du micro.
LIGNES = {
    'moteur': ('fr-FR-RemyMultilingualNeural', '+0%', '+0Hz', 'Moteur !'),
    'ca_tourne': ('fr-FR-HenriNeural', '-5%', '-4Hz', 'Ça tourne.'),
    'sequence': ('fr-FR-YvesNeural', '+6%', '+4Hz', 'Séquence quatre, prise deux.'),
    'action': ('fr-FR-RemyMultilingualNeural', '-8%', '+0Hz', 'Et... action !'),
    'coupez': ('fr-FR-RemyMultilingualNeural', '+12%', '+6Hz', 'Coupez ! Coupez !'),
    'genial': ('fr-FR-RemyMultilingualNeural', '+4%', '+2Hz', "C'était génial, franchement."),
    'recule': ('fr-FR-RemyMultilingualNeural', '+2%', '+0Hz', 'Recule un peu, je veux tout le conteneur dans le cadre.'),
    'encore': ('fr-FR-RemyMultilingualNeural', '-6%', '+0Hz', 'Encore... encore un peu...'),
    'attends': ('fr-FR-RemyMultilingualNeural', '+18%', '+12Hz', 'Attends !'),
}
PRES_DU_MICRO = {'ca_tourne'}


def filtre(nom):
    """Coupe les blancs, puis bande passante et petit écho de dehors d'un caméscope des années 90."""
    pres = nom in PRES_DU_MICRO
    echo = 'aecho=0.8:0.4:20:0.06' if pres else 'aecho=0.8:0.6:35|70:0.12|0.06'
    return ','.join([
        'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.02', 'areverse',
        'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05', 'areverse',
        'highpass=f=%d' % (110 if pres else 170), 'lowpass=f=6000',
        'acompressor=threshold=-20dB:ratio=3:attack=5:release=80', echo, 'apad=pad_dur=0.25',
        'loudnorm=I=%d:TP=-2:LRA=7' % (-15 if pres else -17),
    ])


def duree(path):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-i', path], capture_output=True, text=True)
    for part in r.stderr.split('Duration: ')[1:]:
        h, m, s = part.split(',')[0].split(':')
        return round(int(h) * 3600 + int(m) * 60 + float(s), 2)
    return 0.0


def faire(nom):
    voix, debit, hauteur, texte = LIGNES[nom]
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
