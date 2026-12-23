<p align="center">
  <img src="docs/icon.png" width="112" alt="Icône de PDF Extractor Desktop">
</p>

<h1 align="center">PDF Extractor Desktop</h1>

<p align="center">
  <b>Enregistrer les pages choisies d’un PDF dans un nouveau PDF ou les retirer de l’original – sous Windows et Linux</b><br>
  aperçu des pages · exporter et supprimer · liens et signets conservés · 11 langues d’interface · hors ligne
</p>

<p align="center">
  <a href="LICENSE"><img alt="Licence : Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 2.0" src="https://img.shields.io/badge/Version-2.0-success"></a>
  <img alt="Aucune connexion Internet requise" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <b>Français</b> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

PDF Extractor affiche chaque page d’un PDF sous forme de vignette. Cliquez sur les pages voulues et enregistrez-les dans un nouveau PDF – ou retirez-les de l’original en une seule étape. Tout se passe sur votre ordinateur ; le programme ne se connecte jamais à Internet.

Ceci est l’édition de bureau de l’application Android [PDF Extractor](https://github.com/MolNi1993/PDF-Extractor).

**Téléchargement :** le programme d’installation, l’édition portable, l’AppImage et le paquet `.deb` se trouvent sur la [page Releases](../../releases/latest). Nécessite Windows 10 ou 11 (64 bits) ou une distribution Linux 64 bits (x86-64). Java n’a pas besoin d’être installé.

<table align="center">
<tr>
<td align="center"><img src="docs/images/fr/3_pages.png" width="410" alt="Aperçu des pages avec sélection"><br><sub>Aperçu des pages avec sélection</sub></td>
<td align="center"><img src="docs/images/fr/4_running.png" width="410" alt="Progression et temps restant"><br><sub>Progression et temps restant</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/fr/5_delete.png" width="410" alt="Exporter et supprimer"><br><sub>Exporter et supprimer</sub></td>
<td align="center"><img src="docs/images/fr/6_finished.png" width="410" alt="Résultat (thème sombre)"><br><sub>Résultat (thème sombre)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/fr/2_start.png" width="410" alt="Prise en main"><br><sub>Prise en main</sub></td>
<td align="center"><img src="docs/images/fr/1_language.png" width="410" alt="Premier démarrage : choix de la langue"><br><sub>Premier démarrage : choix de la langue</sub></td>
</tr>
</table>

## Fonctions

* **Aperçu des pages** – chaque page en vignette, en huit tailles, de minuscule à lisible. Un clic sélectionne une page, Maj+clic toute la plage jusqu’à la dernière page cliquée. « Toutes », « Aucune » et « Inverser » facilitent les grandes sélections.
* **Exporter** – crée un nouveau PDF contenant uniquement les pages sélectionnées, dans leur ordre d’origine.
* **Exporter et supprimer** – retire en plus ces pages de l’original. Les deux fichiers sont d’abord écrits entièrement et leur nombre de pages est vérifié ; l’original n’est remplacé qu’ensuite. En cas d’annulation ou d’erreur avant cela, tout reste en l’état.
* **Vraiment supprimées** – les pages supprimées ne restent pas cachées dans le fichier. Les signets, liens et champs de formulaire qui y mènent sont nettoyés, si bien que les pages n’occupent plus de place non plus.
* **Conservé sur les pages restantes** – les liens entre elles, les signets, les champs de formulaire, les commentaires, les calques, les balises d’accessibilité, les numéros de page et les propriétés du document. Les fichiers joints restent uniquement dans l’original.
* **Dossier de sortie** au choix, par défaut celui du PDF d’entrée. Les fichiers existants ne sont jamais écrasés.
* **Progression** – pourcentage, temps écoulé et temps restant estimé dans la fenêtre, la barre de titre et la barre des tâches de Windows. Si un export se termine en arrière-plan, une notification s’affiche.
* **Glisser-déposer** d’un PDF dans la fenêtre, ou « Ouvrir avec » dans le gestionnaire de fichiers.
* **11 langues** – anglais, allemand, mandarin (chinois simplifié), hindi, espagnol, français, arabe, bengali, portugais, russe et ourdou. La langue se choisit au premier démarrage et se modifie sous ⋮ → « Paramètres ». L’arabe et l’ourdou s’affichent de droite à gauche.
* **Thème clair ou sombre**, par défaut celui du système.

## Installation

**Windows**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Setup.exe` | Installation pour l’utilisateur actuel, sans droits d’administrateur. Crée une entrée dans le menu Démarrer et, si vous le souhaitez, un raccourci sur le bureau ainsi que « Ouvrir avec PDF Extractor » dans le menu contextuel des fichiers PDF. Votre programme PDF par défaut ne change pas. |
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Portable.zip` | Décompressez et lancez `PDFExtractor.exe`. Les paramètres et les journaux restent dans le dossier du programme. |

Les fichiers ne sont pas signés avec un certificat payant. Windows SmartScreen peut donc afficher un avertissement au premier démarrage : « Informations complémentaires » → « Exécuter quand même ». Vous pouvez comparer votre téléchargement avec la somme de contrôle dans `SHA256SUMS.txt`.

**Linux**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` | Pour Debian, Ubuntu, Linux Mint et autres : `sudo apt install ./PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` |
| `PDF-Extractor-Desktop-v2.0-Linux-x86_64.AppImage` | Pour toutes les distributions (glibc 2.17 ou plus récente) : rendez-le exécutable (`chmod +x`) et lancez-le. |

## Raccourcis clavier

| | |
|---|---|
| Ctrl+O | Ouvrir un PDF |
| Ctrl+A / Ctrl+Shift+A | Sélectionner toutes les pages / aucune |
| Ctrl+I | Inverser la sélection |
| Ctrl++ / Ctrl+- | Pages plus grandes / plus petites (aussi Ctrl+molette) |
| Ctrl+E | Exporter |
| Ctrl+Shift+E | Exporter et supprimer |
| Ctrl+L | Journaux de débogage |
| Ctrl+, | Paramètres |

## Bon à savoir

* Les PDF qui exigent un mot de passe à l’ouverture ne peuvent pas être traités. Ceux qui sont seulement protégés contre l’impression ou la copie peuvent l’être ; les résultats sont enregistrés sans cette protection.
* Une signature numérique devient invalide lorsque des pages sont retirées, car elle ne vaut que pour le fichier inchangé.
* Si un autre programme modifie le PDF ouvert, PDF Extractor le recharge avant l’export et vous demande de sélectionner à nouveau les pages.
* Windows ne peut pas remplacer un fichier ouvert dans un autre programme. Dans ce cas, le nouveau PDF est enregistré, l’original reste inchangé et un message vous en informe.

## Données et confidentialité

Le programme ne contient ni fonction réseau, ni télémétrie, ni recherche de mises à jour. Il n’enregistre que ses paramètres et ses journaux de débogage :

| | Paramètres | Journaux |
|---|---|---|
| Windows | `%LOCALAPPDATA%\PDF Extractor` | `…\logs` |
| Windows, portable | `data` dans le dossier du programme | `data\logs` |
| Linux | `~/.config/pdf-extractor` | `~/.local/state/pdf-extractor/logs` |

Le journal de débogage est actif pendant les 24 premières heures après le premier démarrage, puis seulement pendant la première minute après chaque démarrage (durée réglable, ou en permanence). Il contient des noms de fichiers, des numéros de page, des heures, le système d’exploitation et les erreurs, mais aucun contenu de vos PDF ; le chemin de votre dossier personnel est remplacé par `~`. Après un plantage, un rapport est toujours enregistré dans le même dossier.

## Compiler soi-même

Prérequis : JDK 17 ou plus récent. Les paquets des deux systèmes se construisent sous Linux et nécessitent en plus `curl`, `python3`, `unzip`, `nsis`, `gcc-mingw-w64-x86-64`, `squashfs-tools` et `dpkg-deb`.

```bash
./gradlew run                              # lancer le programme depuis le code source
./gradlew test                             # tests automatiques
bash packaging/build_packages.sh           # tous les paquets dans build/packages/
bash packaging/build_packages.sh windows   # un seul système d’exploitation
./gradlew screenshots                      # images dans docs/images/
python3 tools/gen_strings.py               # régénérer les textes des 11 langues
```

Tous les textes se trouvent dans `tools/strings/*.py`, chaque entrée avec toutes les langues côte à côte.

## Logiciels tiers

[Apache PDFBox](https://pdfbox.apache.org/), [PDFium](https://pdfium.googlesource.com/pdfium/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) et un environnement Java réduit d’[Eclipse Temurin](https://adoptium.net/). La liste complète avec les licences se trouve dans [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

## Licence

[Apache License 2.0](LICENSE)
