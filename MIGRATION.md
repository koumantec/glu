# Migration du socle technique (glu 6.0.0)

Ce document décrit la migration de glu 5.6.1 vers Java 25, Groovy 6.0.0, Jetty 12 et
ZooKeeper 3.10.0, ainsi que tous les composants qu'il a fallu faire évoluer avec eux.

La console (Grails 2.5) n'est **pas** migrée dans cette étape : elle est sortie du build et
fera l'objet d'une seconde PR (voir [Console : plan de migration](#console--plan-de-migration)).

## Construire et tester

Prérequis : un JDK 25 (`JAVA_HOME` doit pointer dessus). Gradle est fourni par le wrapper.

```bash
./gradlew test       # compile et lance tous les tests
./gradlew package    # construit les packages (agent, ZooKeeper, packaging-all, ...)
./gradlew release    # publie dans out/release (dépôt maven local)
```

Les sorties sont dans `out/build`.

## Versions

| Composant | Avant | Après | Remarque |
|---|---|---|---|
| Java | 1.7 | **25** | `options.release = 25` |
| Gradle | 2.3 | **9.9.3** | voir [Build](#build-gradle) |
| Groovy | 2.4.3 (`groovy-all`) | **6.0.0** (modules `org.apache.groovy`) | |
| Jetty (script glu) | 8.1.10 (`jetty-distribution`) | **12.1.15** (`jetty-home`, environnement ee10) | |
| Jetty (embarqué dans l'agent) | 7/8 via Restlet | **12.0.39** | imposé par Restlet 2.6.1 |
| ZooKeeper | 3.4.6 | **3.10.0** | |
| Restlet | 2.1.2 | **2.6.1** | première version basée sur Jetty 12 / Jakarta |
| API Servlet (webapp exemple) | `javax.servlet` 2.5 | **`jakarta.servlet` 6.1** | |
| slf4j | 1.7.10 | 2.0.20 | |
| log4j | 1.2.17 | **reload4j 1.2.27** | remplaçant compatible et maintenu |
| Ant | (via Groovy) | 1.10.18 | |
| Ivy | 2.4.0 | 2.5.3 | |
| commons-cli / commons-io | 1.2 / 2.2 | 1.11.0 / 2.22.0 | |
| Jackson | 1.x (via utils-misc) | 2.22.4 | |
| JUnit | 4.12 | 4.13.2 | |

### Choix de version expliqués

- **Jetty 12.0 dans l'agent, 12.1 dans le script.** Le serveur REST de l'agent passe par le
  connecteur Jetty de Restlet. Restlet 2.6.1 est compilé contre Jetty 12.0, c'est donc la
  version embarquée la plus proche qui fonctionne. Le script glu `JettyGluScript`, lui,
  déploie une distribution `jetty-home` 12.1.15 indépendante de Restlet.
- **Restlet 2.6.1.** Le connecteur client `ext.httpclient` (Apache HttpClient 4) n'existe
  plus. Le client utilise désormais le connecteur Jetty (`org.restlet.ext.jetty.HttpClientHelper`).
- **reload4j au lieu de log4j 2.** Toute la configuration existante (`log4j.xml`) est
  conservée telle quelle. Une migration vers log4j 2 ou logback reste possible plus tard.
- **Gradle 9.9.3.** Les plugins `org.linkedin.gradle-plugins` 2.2.8 utilisés à l'origine ne
  sont plus téléchargeables (bintray/jcenter ont fermé) et ne fonctionnent pas avec Gradle 9.
- **Bibliothèques internalisées.** `utils-misc` 2.1.0 et `utils-zookeeper` 2.1.0 (du même
  auteur) n'étaient publiées que sur bintray. Leurs sources (versions 3.0.1 et 2.1.0) sont
  maintenant dans `libs/` et compilées avec le reste du projet.

## Build Gradle

- Les plugins LinkedIn sont remplacés par trois plugins locaux dans `buildSrc` :
  - `glu.userConfig` : charge `userConfig` (même format qu'avant).
  - `glu.cmdline` : tâches `package-assemble`, `package`, `package-install`,
    `package-clean-install`, configuration `lib`, extension `cmdline { ... }`. L'ancien
    `project.convention.plugins.cmdline` devient l'extension `project.cmdline`.
    `package-assemble` repart désormais d'un dossier vide (`package-assemble-clean`).
  - `glu.release` : publication `maven-publish` dans `out/release` (jar + package tgz).
- `compile` / `testCompile` deviennent `api` / `implementation` / `testImplementation`
  (plugin `java-library`).
- Dépôts : `mavenCentral()` plus le dépôt local optionnel. `repositories.gradle` est supprimé.
- Exclusions globales : `log4j:log4j`, `slf4j-log4j12`, `ch.qos.logback` (ajouté par
  ZooKeeper 3.10) et `jetty-slf4j-impl` (ajouté par Restlet, il prendrait le pas sur reload4j).
- Tests : `useJUnit()`, `--enable-native-access=ALL-UNNAMED` (sigar, snappy) et
  `user.timezone=UTC`.

## Groovy 6 : changements de code

- `def class X` ne compile plus. Il est remplacé par `class X` (une trentaine de fichiers).
- Imports déplacés :
  - `groovy.util.GroovyTestCase` devient `groovy.test.GroovyTestCase`.
  - `groovy.util.CliBuilder` devient `groovy.cli.commons.CliBuilder` (idem pour `OptionAccessor`).
  - `groovy.util.AntBuilder` devient `groovy.ant.AntBuilder`.
  - `groovy.util.XmlSlurper` / `XmlParser` deviennent `groovy.xml.*`.
- **Valeur de vérité d'un `File`.** En Groovy 6, `if(file)` est faux quand le fichier
  n'existe pas (avant : faux seulement si `null`). glu s'appuie partout sur l'ancien
  comportement (création de chemins, `FileSystemImpl`, ...). Le module d'extension
  `GluCompatExtension` (`libs/utils-misc/.../org/linkedin/groovy/util/compat`) rétablit
  l'ancienne sémantique pour tout le code chargé avec glu.
- Accès à un champ `protected` hérité d'une classe Java (`URLConnection.connected`) :
  il faut écrire `this.@connected`.
- `instanceof List<String>` n'est plus accepté. On écrit `instanceof List`.
- `IntRange.toString()` affiche maintenant `0..-1` au lieu de `[0..-1]`. Cela change le
  `toString()` des filtres système (test `TestSystemFilters` adapté).
- `AntBuilder6068` (contournement d'un bug Groovy 1.x) est supprimé.

## Restlet 2.6 : changements de comportement

- `org.restlet.ext.ssl.DefaultSslContextFactory` devient
  `org.restlet.engine.ssl.DefaultSslContextFactory` (impacte `AgentMain` et la configuration
  `sslContextFactory`).
- `org.restlet.engine.header.Header` devient `org.restlet.data.Header`.
- `Client.connectTimeout` n'existe plus. On utilise le paramètre de contexte `connectTimeout`.
- `HttpsClientHelper` (client TLS mutuel de la console et d'agent-cli) est réécrit sur
  le client Jetty. Comme avant, la vérification du nom d'hôte est désactivée : les
  certificats glu sont auto-signés et identifient l'agent, pas l'hôte.
- Une réponse 200 sans corps est transformée en 204 par Restlet. `TagsResource` renvoie
  donc un corps explicite pour `HEAD`.
- Une réponse `HEAD` expose maintenant un type de média. `AgentRestClient` lit le statut.

## ZooKeeper 3.10

- `FileTxnSnapLog` prend des `File` (`StandaloneZooKeeperServer`).
- Dépendances "provided" dans le pom ZooKeeper qu'il faut fournir explicitement :
  - `snappy-java` (snapshots), pour le serveur et les tests embarqués.
  - `metrics-core` 4.1.12.1 (métriques serveur). Sans lui le serveur ne démarre pas.
  - `commons-cli` (pour `zkCli.sh`).
- Scripts du package `zookeeper-server` (issus de ZooKeeper 3.4) :
  - `zkEnv.sh` : suppression des chemins JDK 1.6 codés en dur. On utilise `JAVA_HOME`,
    sinon `java` du `PATH`.
  - `zkServer.sh status` envoie `srvr` au lieu de `stat` (commande non autorisée par
    défaut depuis 3.5).
- Le serveur admin HTTP de ZooKeeper (Jetty) n'est pas embarqué. ZooKeeper le désactive
  automatiquement.

## Jetty 12 : script glu `JettyGluScript`

- Distribution `jetty-home` avec la séparation `JETTY_HOME` (installation, en lecture
  seule) et `JETTY_BASE` (`jetty-base/` : `start.d`, `webapps`, `wars`, `logs`).
- Modules activés : `server`, `http`, `jmx`, `ee10-deploy`, `ee10-jsp`. Le port
  (`jetty.http.port`) doit être déclaré **avant** les modules dans `start.d/glu.ini`,
  sinon il ne s'applique qu'à l'environnement ee10.
- Les contextes utilisent `org.eclipse.jetty.ee10.webapp.WebAppContext`.
- `jetty.sh` refuse les propriétés système sans valeur
  (`-Dcom.sun.management.jmxremote=true`).
- Logs GC : `-Xloggc` / `-XX:+PrintGCDateStamps` (supprimés depuis Java 9) deviennent
  `-Xlog:gc*:file=...:time`.
- **Changement de comportement du monitoring.** Jetty 12 n'envoie plus de message de
  statut HTTP personnalisé (la webapp exemple répondait `503 BUSY`). Le script lit donc
  l'état dans l'en-tête `X-glu-monitoring`, que la webapp exemple envoyait déjà.
  `JettyGluScript.getMonitorState()` lit l'en-tête et, à défaut, le message de statut, ce qui
  reste compatible avec les anciennes webapps.
- Webapp exemple : `javax.servlet` devient `jakarta.servlet`, `web.xml` passe au schéma
  Jakarta EE 6.0.

## Java 25 : autres adaptations

- `keytool` génère du PKCS12 par défaut, ce qui impose mot de passe de clé = mot de passe du
  keystore. `KeysGenerator` force `-storetype JKS` pour garder des mots de passe distincts
  (modèles existants inchangés).
- Scripts shell (`agentctl.sh`, `master_conf.sh`, `agent-cli.sh`, `setup.sh`, `zk.sh`,
  `tutorial.sh`, ...) :
  - La détection de version lisait `java version "1.x"` et ignorait OpenJDK. Elle exige
    maintenant Java 25.
  - Plus de `tools.jar` (supprimé depuis Java 9).
  - `-XX:+PrintGCDateStamps -Xloggc` deviennent `-Xlog:gc*`.
  - Débogage : `-Xdebug -Xnoagent -Xrunjdwp` devient `-agentlib:jdwp=...`.
- Jackson 2 : constructeurs des sérialiseurs mis à jour (`MetadataStyleSerializerFactory`).

## Vérifications effectuées

- `./gradlew test` : tous les modules du socle (environ 370 tests), y compris les 4 tests
  `TestJettyGluScript`, qui démarrent un vrai Jetty 12.1.15 avec la webapp exemple.
- `./gradlew package` : tous les packages sont produits.
- Démarrage réel à partir des packages, avec le modèle `tutorial` :
  1. `zookeeper-server` (3.10.0) démarre, `zkServer.sh status` et `zkCli.sh` répondent.
  2. `setup.sh -D` / `-Z` génère l'agent et charge la configuration dans ZooKeeper.
  3. L'agent démarre sur Java 25 (HTTPS 12906), lit sa configuration dans ZooKeeper et s'y
     enregistre.
  4. `agent-cli.sh -H` interroge l'agent en TLS mutuel.

### Échecs de tests connus (liés à l'environnement)

Ces deux tests échouent uniquement quand ils sont lancés en `root` et passent avec un
utilisateur normal. Ils vérifient des erreurs de permission que `root` ne déclenche pas :

- `TestFileSystem.testSafeOverwrite` (util-groovy)
- `TestShell.testRecurse` (utils)

Les tests qui comparaient le texte exact d'un message système (erreur bash, `java -version`,
alerte TLS 1.3 `certificate required`) calculent maintenant le message attendu ou acceptent
les variantes récentes.

## Console : plan de migration

`console-webapp` et `console-server` sont exclus de `settings.gradle`. La console repose sur
Grails 2.5 (Groovy 2, javax, Hibernate 3), incompatible avec Groovy 6 et Java 25.

Conséquences dans cette PR :

- `packaging-all` ne contient plus le package `console-server`. `setup.sh -D` doit donc être
  lancé avec `--agents-only` / `--zookeeper-clusters-only`. `tutorial.sh` ne fonctionnera
  pas tant que la console n'est pas migrée.
- `console-cli` (client en ligne de commande, sans Grails) est toujours construit.
- Dans `orchestration-engine`, les 3 classes `DbCommandExecution`,
  `UserCustomDeltaDefinition` et `LightUserCustomDeltaDefinition` étaient des entités GORM
  (`@Entity` Grails). L'annotation est retirée et les champs `id` / `version` sont déclarés
  explicitement : les classes restent utilisables comme simples objets.

Plan proposé pour la seconde PR :

1. **Grails 7** (Jakarta EE 10, Spring Boot 3, Java 17+). C'est la seule voie réaliste
   pour garder le code de la console. Point bloquant : Grails 7 est basé sur
   **Groovy 4**. Il faudra soit attendre une version de Grails compatible Groovy 5/6,
   soit construire la console à part en Groovy 4, en communiquant avec le socle
   uniquement via l'API REST de l'agent et les jars `*-api` compilés pour Java 17+.
2. Réécrire la couche GORM (Hibernate 5/6) et remettre `@Entity` sur les 3 classes
   ci-dessus, ou les déplacer dans la console.
3. Remplacer Shiro 1.2 par Shiro 2.x (Jakarta) ou Spring Security.
4. Mettre à jour Bootstrap 2.3 et les ressources Grails (asset-pipeline).
5. Réintégrer `console-server` dans `packaging-all` (package `jetty-home` 12 comme pour le
   script glu) et réactiver `tutorial.sh`.

## Points d'attention

- Le fichier `RESTLET-2.1.2-EPL-LICENSE.html` des packages porte encore l'ancienne version.
  La licence de Restlet 2.6 doit être vérifiée avant une release.
- `sigar` 1.6.4 (bibliothèque native de 2010) fonctionne encore avec Java 25 grâce à
  `--enable-native-access=ALL-UNNAMED`, mais n'est plus maintenue. Il faudra la remplacer
  à terme (par exemple par OSHI).
- La documentation Sphinx (`docs/manual`) n'a pas été mise à jour.
