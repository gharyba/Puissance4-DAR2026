# Puissance 4, mini-projet DAR

Youssef Gharbi et Yassine Hariz, LSI3 groupe 3.1, Faculté des sciences de Sfax.

Le jeu propose une partie contre l’ordinateur ou contre un ami. Le serveur valide les coups, garde le plateau et le score, puis envoie les événements aux clients Java Swing.

## Technologies du cours

| Technologie | Rôle dans le projet |
| --- | --- |
| Java RMI | Le client appelle à distance `join`, `play`, `getState`, `nextRound` et `leave`. Le serveur publie l'objet dans le registre RMI. |
| JMS / ActiveMQ | Le serveur envoie des `TextMessage` dans un `Topic`. Chaque client reçoit les événements avec un `MessageListener`. |
| Swing | Interface graphique : plateau, boutons de colonnes, noms, score et messages. |

RMI et JMS sont les **deux technologies réparties** demandées au minimum. Swing sert à remplacer la console. Il n'y a pas de code Socket direct dans ce projet.

## Règles du jeu

- Il y a deux places, une rouge et une jaune. En solo, le joueur est rouge et l’ordinateur est jaune.
- Le joueur rouge commence la première manche ; le premier joueur alterne aux manches suivantes.
- Chaque joueur joue à son tour dans une colonne non pleine. Le jeton tombe dans la case libre la plus basse.
- Quatre jetons alignés horizontalement, verticalement ou en diagonale donnent la victoire.
- Le serveur refuse un coup hors tour ou dans une colonne pleine. Le score reste visible entre les manches.
- L’ordinateur joue sur le serveur. Il cherche d’abord un coup gagnant, puis essaie de bloquer une victoire immédiate du joueur. Sinon, il prend une colonne libre proche du centre.

## Préparer et lancer

Prérequis : JDK 8 ou supérieur et Maven. Sous Windows PowerShell, depuis ce dossier :

```powershell
.\build.ps1
```

Lancer ActiveMQ dans un **premier terminal**.

```powershell
java -cp 'target/classes;target/dependency/*' dar.game.server.BrokerLauncher
```

Dans le **deuxième**, lancer le serveur de jeu :

```powershell
java -cp 'target/classes;target/dependency/*' dar.game.server.GameServer
```

Dans un **troisième terminal**, lancer le client Swing. En mode ami, lancer un deuxième client avec la même commande.

```powershell
java -cp 'target/classes;target/dependency/*' dar.game.client.GameClient
```

- **Contre l’ordinateur**. Choisir ce mode, saisir un nom et cliquer sur **Rejoindre**. La partie commence tout de suite.
- **Avec un ami**. Dans chaque fenêtre, choisir ce mode et saisir un nom différent. Le premier joueur attend que le second clique sur **Rejoindre**.

Le client s’ouvre sur l’accueil Atelier. Une fois le mode choisi et le nom saisi, **Rejoindre** ouvre l’écran de jeu avec le plateau, le score et le journal JMS.

Après une victoire ou un match nul, **Nouvelle manche** permet de rejouer en conservant le score. **Quitter la partie** termine la partie et ramène les joueurs à l’accueil.

Pour jouer sur deux machines du même réseau, lancer le broker et le serveur sur la machine serveur. Démarrer le serveur avec son adresse IP locale comme argument : `dar.game.server.GameServer ADRESSE_IP`. Sur chaque machine cliente, lancer `dar.game.client.GameClient ADRESSE_IP 1099`. Les ports 1099 et 1100 (RMI) et 61616 (JMS) doivent être accessibles.

## Vérifier le fonctionnement

```powershell
java -cp 'target/classes;target/dependency/*' dar.game.server.GameCheck
```

Cette vérification démarre un broker temporaire. Elle couvre une partie à deux, les coups gagnants et défensifs de l’ordinateur, les notifications JMS, le score entre les manches et le retour au choix du mode. Arrêter le broker normal avant de la lancer pour libérer le port 61616.

## Architecture à présenter

```mermaid
flowchart LR
    A[Client Swing rouge] -->|join / play / getState| S[Serveur RMI]
    B[Client Swing jaune] -->|join / play / getState| S
    S -->|TextMessage| T[Topic ActiveMQ]
    T -->|MessageListener| A
    T -->|MessageListener| B
```

Le serveur conserve le plateau en mémoire. Ses méthodes sont `synchronized` pour éviter deux coups simultanés incohérents. Les messages JMS servent à prévenir les clients d'un nouveau coup ou d'une victoire ; l'état officiel du jeu reste sur le serveur RMI.

## Capsule vidéo

La capsule de 2 min 15 s montre l’accueil Atelier, un coup bloqué par l’ordinateur et une partie à deux jusqu’à la manche suivante. Elle explique aussi les rôles de RMI et de JMS. Le fichier vidéo accompagne le lien du dépôt lors de la remise.

## Limites

Le serveur héberge une seule partie à la fois. Fermer la fenêtre normalement termine la partie. Le plateau et les scores sont conservés en mémoire jusqu’à la fin de la partie ou au redémarrage. Les messages du Topic ne sont pas conservés pour un client déconnecté.
