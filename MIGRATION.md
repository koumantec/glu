# Migration du socle technique (glu 6.0.0)

Ce document décrit la migration de glu 5.6.1 vers Java 25, Groovy 6.0.0, Jetty 12 et
ZooKeeper 3.10.0, ainsi que tous les composants qu'il a fallu faire évoluer avec eux.

La migration s'est faite en deux étapes : le socle (agent, ZooKeeper, orchestration, packaging)
puis la console (Grails 2.5 vers Grails 8, voir [Console : Grails 8](#console--grails-8)).

## Construire et tester

Prérequis : un JDK 25 (`JAVA_HOME` doit pointer dessus). Gradle est fourni par le wrapper.

```bash
./gradlew test       # compile et lance tous les tests
./gradlew :console:org.linkedin.glu.console-webapp:integrationTest  # tests d'intégration de la console
./gradlew package    # construit les packages (agent, console, ZooKeeper, packaging-all, ...)
./gradlew release    # publie dans out/release (dépôt maven local)
```

Les sorties sont dans `out/build`.

La documentation html (Sphinx) est optionnelle. Elle est construite et embarquée dans la console
seulement si `make` et `sphinx-build` sont dans le `PATH` (par exemple `pip install sphinx`).
Sinon le build l'ignore avec un avertissement. `-Pno.documentation=true` l'ignore toujours,
`-Pno.documentation=false` l'exige.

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
| Grails (console) | 2.5 | **8.0.0** | Spring Boot 4, Jakarta EE 11, voir [Console](#console--grails-8) |
| Jetty (console-server) | 8.1 (`jetty-distribution`) | **12.1.15** (`jetty-home`, environnement ee11) | |
| Hibernate / GORM (console) | 3.6 / GORM 3 | 5.6 / GORM 8 | |
| Shiro (console) | 1.2 (plugin Grails) | **3.0.2** (jakarta, sans plugin) | |
| HSQLDB (console) | 1.8 | 2.7.4 | |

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

## Console : Grails 8

La console passe de Grails 2.5 (Groovy 2, javax, Hibernate 3, Shiro 1.2, Jetty 9) à
**Grails 8.0.0** (Spring Boot 4, Spring 7, Jakarta EE 11, Hibernate 5.6 / GORM 8, Shiro 3) et est
de nouveau dans le build, le packaging et `tutorial.sh`.

### Grails 8 sur Groovy 6

Grails 8 est construit sur Groovy 5, glu sur Groovy 6 :

- `console-webapp/build.gradle` force tous les modules `org.apache.groovy` à la version de glu.
- `groovy-callsite` (les anciens call sites, sortis du coeur de Groovy 6) est ajouté : les jars
  Grails sont compilés en mode non indy et en ont besoin.
- Spock (2.4-groovy-5.0, fourni par la BOM Grails) n'accepte pas Groovy 6 par défaut : les tests
  tournent avec `-Dspock.iKnowWhatImDoing.disableGroovyVersionCheck=true` (compilation et
  exécution).
- Groovy 6 ne convertit plus un `long` primitif vers un paramètre `Serializable` :
  `DbDeployment.get(id as long)` devient `DbDeployment.get(id as Long)`.

### Structure de l'application

- Plugin Gradle `org.apache.grails.gradle.grails-web` / `grails-gsp`, plus de wrapper ni de
  `BuildConfig.groovy` : les dépendances sont dans `build.gradle`.
- `Application.groovy` (nouveau) : point d'entrée Spring Boot. Il ajoute les packages de
  l'orchestration (`delta`, `commands`) pour que les 3 entités GORM qui y sont définies
  (`@grails.gorm.annotation.Entity` remis sur `DbCommandExecution`, `UserCustomDeltaDefinition`
  et `LightUserCustomDeltaDefinition`) soient trouvées.
- `BootStrap`, `UrlMappings` et les taglibs sont déplacés dans le package
  `org.linkedin.glu.console` : Grails 8 ne détecte plus les artefacts du package par défaut.
- `web-app/` devient `src/main/webapp/`, `test/unit` devient `src/test/groovy` et
  `test/integration` devient `src/integration-test/groovy`.
- La webapp est livrée en war classique (`build/distributions`) déployé dans Jetty. Le war
  "Spring Boot" exécutable (`bootWar`, classifier `boot`) et `./gradlew bootRun` (Tomcat embarqué,
  `http://localhost:8080/console`) servent au développement.

### Configuration

- `Config.groovy` devient `application.groovy` et `DataSource.groovy` passe dans
  `application.yml`.
- Le fichier externe `glu-console-webapp.groovy` est chargé par `spring.config.import`
  (`application.yml`, une seule chaîne séparée par des virgules) aux mêmes emplacements
  qu'avant : `conf/` du répertoire courant, `~/.org.linkedin.glu/`, puis les propriétés système
  `org.linkedin.glu.console.config.location` (production) et
  `org.linkedin.glu.console.dev.config.location` (développement et tests d'intégration, fichier
  généré par la tâche `devConfig`).
- Les valeurs de configuration Grails sont des `NavigableMap` : `ConsoleConfig` les convertit
  en collections simples. Une valeur absente n'est plus un `ConfigObject` mais un "navigateur"
  dont `toString()` vaut `null` (`GluGroovyLangUtils.getOptionalBoolean` en tient compte).
- Le DSL `log4j = { ... }` n'existe plus : la console utilise log4j (reload4j) configuré par
  `conf/log4j.xml` (`src/main/resources/log4j.xml` pour `bootRun`). Le système de logs de
  Spring Boot est désactivé en production (`-Dorg.springframework.boot.logging.LoggingSystem=none`).
  Le modèle `glu-console-webapp.groovy.gtmpl` ne génère plus de bloc `log4j` et le token
  `configTokens.log4j` n'est plus utilisé.

### GORM 8 / Hibernate 5.6

- Accès par champ : le champ doit porter le nom de la propriété (`_content` devient `content`
  dans `DbSystemModel` et `UserCustomDeltaDefinition`). Comme Hibernate lit directement le champ,
  le contenu de `UserCustomDeltaDefinition` est recalculé tout de suite quand la définition
  change (il était calculé à la demande par le getter).
- Toute écriture (`save(flush: true)`, `executeUpdate`, `flush()`) doit être dans une
  transaction : les stockages (`SystemStorageImpl`, `CustomDeltaDefinitionStorageImpl`,
  `ModelController`, `UserController`, `FabricController`, ...) utilisent `withTransaction`.
- `hibernate.flush.mode` passe de `manual` à `COMMIT` : avec `MANUAL`, GORM 8 ne flushait jamais
  les mises à jour (ex : changement du modèle courant perdu), et avec `AUTO` l'intercepteur
  "open session in view" flushe à la fin de chaque requête, hors transaction
  (`TransactionRequiredException`). Conséquence : dans une transaction, une requête ne voit une
  mise à jour en attente qu'après un `save(flush: true)`.
- Les paramètres HQL positionnels (`?`) ne sont plus acceptés : paramètres nommés.
- La contrainte `unique: 'username'` de GORM 8 ignore un `username` nul (entrées partagées) : elle
  est remplacée par un validateur (`isNameUniqueForUser`).
- Le cache de second niveau Hibernate est désactivé (le plugin ehcache Hibernate 3 n'existe
  plus). Ehcache reste utilisé pour le cache des sessions utilisateur.

### Sécurité : Shiro 3

Le plugin Grails Shiro n'existe plus. Shiro 3.0.2 (jakarta) est utilisé directement
(`resources.groovy`) :

- `ShiroLdapRealm` étend `AuthorizingRealm` (authentification base de données puis LDAP,
  rôles `USER` / `RELEASE` / `ADMIN` inchangés).
- `DefaultWebSecurityManager` + `GluShiroFilter` (`AbstractShiroFilter`) enregistré par un
  `FilterRegistrationBean` sur `/*`. Le security manager est aussi enregistré comme singleton
  (`SecurityUtils.setSecurityManager`), comme le faisait le plugin, pour l'audit dans les
  threads de déploiement.
- Les filtres Grails 2 (`*Filters.groovy`) deviennent des intercepteurs :
  `AuthInterceptor` (authentification REST en basic auth et UI, contrôle des rôles),
  `UserPreferencesInterceptor` et `CurrentFabricInterceptor` (remplace les
  `beforeInterceptor` des contrôleurs).

### Contrôleurs, vues et tags

- Les actions closures deviennent des méthodes, les `action: list` deviennent `action: 'list'`.
- `javax.servlet` devient `jakarta.servlet`. `HttpServletResponse.setStatus(int, String)`
  n'existe plus en Servlet 6 : seul le code est positionné.
- Tags supprimés par Grails et réimplémentés dans la console : `g:remoteFunction`,
  `g:remoteLink`, `g:submitToRemote` (`RemoteTagLib`, jQuery), `g:actionSubmit`
  (`CompatTagLib`, via l'attribut html 5 `formaction`, le paramètre `_action_xxx` n'étant plus
  traité) et `g:renderException`.
- `<g:javascript library="jquery">` / `<r:layoutResources/>` (plugin resources) sont remplacés
  par des balises `<script>` (jQuery 1.11.1 dans `src/main/webapp/js`).

### console-server : Jetty 12.1 (ee11)

- Le package contient `jetty-home-12.1.15` (intact, `JETTY_HOME`) et un `jetty-base` propre à
  la console (`JETTY_BASE`) : `start.d/console.ini` active les modules `server`, `http`, `jmx`,
  `ee11-annotations` et `ee11-deploy` (Spring 7 exige Servlet 6.1, donc l'environnement ee11).
- Les contextes `@jetty.distribution@/contexts/*.xml` deviennent `jetty-base/webapps/console.xml`
  et `glu.xml` (`org.eclipse.jetty.ee11.webapp.WebAppContext`). `glu.xml` sert le répertoire
  `glu/` (scripts, wars, tgzs) en statique. Le modèle `pre-cleanup.ctmpl` est supprimé.
- Le `web.xml` généré par `setup.sh` ne contient plus que la durée de session : l'application
  démarre par le `ServletContainerInitializer` de Spring (il ne doit pas être
  `metadata-complete`).
- Le war ne contient ni l'API servlet ni Tomcat (fournis par Jetty / réservés à `bootRun`).
- Les logs de la console sont dans `jetty-base/logs` (`console.log`, `start-stop.log`).
- `ConsoleServerPackager` cherche `jetty-home-*` au lieu de `jetty-distribution-*`.

### Agent : vérification SNI de Jetty 12

Jetty 12 ajoute automatiquement un `SecureRequestCustomizer` aux connecteurs HTTPS, qui répond
`400: Invalid SNI` quand l'hôte appelé ne correspond pas au certificat du serveur. La console
appelle les agents par leur IP (`glu.agent.hostnameFactory`) et les certificats glu ne sont pas
liés à un hôte (authentification mutuelle) : `GluHttpsServerHelper` (agent-rest-common, enregistré
dans `META-INF/services/org.restlet.engine.ServerHelper`) désactive cette vérification, comme
avec Jetty 9. Sans cela, l'agent refusait toutes les requêtes de la console (`Bad Request (400)`).

### Tests de la console

Les tests JUnit Grails 2 (`GrailsUnitTestCase`, `ControllerUnitTestCase`, `IntegrationTestMixin`)
sont portés en Spock (`ControllerUnitTest`, `@Integration` / `@Rollback`), en gardant le corps des
tests : 11 tests unitaires (`test`) et 17 tests d'intégration (`integrationTest`).

### Vérification de bout en bout

`tutorial.sh start` (à partir de `./gradlew package`) démarre ZooKeeper, l'agent et la console
(Jetty 12.1.15). Vérifié : connexion `admin` / `admin`, pages principales (dashboard, agents,
plans, modèle, audit, commandes, admin), chargement du modèle `hello-world` par l'API REST, plan
`deploy` exécuté avec succès sur l'agent (delta vide ensuite), commandes shell sur l'agent.

## Cryptographie : algorithmes modernisés

Tous les usages de la cryptographie ont été passés en revue (agent, console, orchestration,
packaging, scripts, configurations). Les algorithmes faibles ne sont plus utilisés pour produire
de nouvelles valeurs. Ils ne restent que là où il faut **relire** des données produites par
glu 5.x (lecture seule, marquées `@Deprecated` / `legacy`), pour qu'une installation existante
continue de fonctionner pendant la migration.

| Usage | Avant | Après | Données existantes |
|---|---|---|---|
| Mots de passe des utilisateurs de la console (`DbUserCredentials`) | bcrypt (coût 12, mot de passe tronqué à 72 octets) ou SHA-1 + sel constant | **Argon2id** (RFC 9106 : 64 Mio, t=3, p=4, sel aléatoire 16 octets), format PHC `$argon2id$v=19$...` (BouncyCastle) | anciens hachages acceptés, recalculés en Argon2id à la première connexion réussie |
| Secrets chiffrés de la console (`EncryptionUtils`, `Encrypted-...(...)`) | AES-128-CBC (non authentifié) | **AES-256-GCM** (IV 96 bits aléatoire, tag 128 bits, nom de clé authentifié) | `Encrypted-AES/CBC/PKCS5Padding(...)` toujours déchiffré |
| Keystore des clés de chiffrement (`console.secretkeystore`) | JCEKS, clés AES 128 bits | **PKCS12**, nouvelles clés AES 256 bits | type du keystore détecté automatiquement (JCEKS / JKS / PKCS12) |
| Flux chiffrés (`GluGroovyIOUtils.encryptStream`) | Blowfish/ECB, mot de passe utilisé tel quel comme clé | **AES-256-GCM**, clé dérivée par PBKDF2-HMAC-SHA256 (600 000 itérations, sel aléatoire) | pas de reprise (aucune donnée persistée par glu dans ce format) |
| Mots de passe dans les fichiers de configuration (keystores, `*Password`) | base64 « mélangé » (simple brouillage, graine SHA-1) | **AES-256-GCM** (`{AES256-GCM}...`), clé dérivée par PBKDF2-HMAC-SHA256 | valeurs sans préfixe toujours décodées (avertissement dans le log de l'agent) |
| Checksums des keystores / truststores (`keystoreChecksum`...) | SHA-1 salé, base64 mélangé | **SHA-256** (`sha256:<hex>`) | anciens checksums toujours vérifiés (avertissement) |
| Authentification de la configuration envoyée à l'agent (`/config`) | SHA-1(clé ‖ message) | **HMAC-SHA256** (`hmac-sha256:<hex>`) | l'agent accepte encore l'ancien format (console 5.x) |
| Identifiant d'un modèle de système (`systemId`), ETag du modèle, checksum des packages | SHA-1 | **SHA-256** (64 caractères hexa) | voir ci-dessous |
| Liens `.lnk` du packaging, clé de cache des scripts de l'agent | SHA-1 | **SHA-256** | `.lnk` à 40 caractères (SHA-1) encore vérifiés |
| `shell.sha1(file)` (API des scripts glu) | SHA-1 | conservé mais `@Deprecated` : utiliser `shell.sha256(file)` ou `shell.digest(file, 'SHA3-256')` | — |
| Keystores générés par l'outil de setup et clés de dev (`dev-keys`) | JKS, RSA 2048, SHA1withRSA | **PKCS12**, **RSA 3072**, **SHA384withRSA** | les keystores JKS existants restent lisibles |
| Mots de passe des keystores dérivés du mot de passe maître (setup) | SHA-1(maître ‖ nom) | **HMAC-SHA256**(maître, nom) | — |
| TLS agent ↔ console | tout sauf SSLv2Hello/SSLv3 | **TLS 1.3 et TLS 1.2 uniquement** (serveur de l'agent et client de la console) | — |

Hors du code glu, Java 25 désactive déjà par défaut TLS 1.0/1.1, les suites RC4/3DES/DES et
les certificats signés en MD5 (`jdk.tls.disabledAlgorithms`, `jdk.certpath.disabledAlgorithms`).

### Ce qu'il faut faire lors de la mise à jour

1. **Rien n'est bloquant** : une installation 5.x démarre telle quelle (anciens mots de passe
   chiffrés, checksums, keystores JKS/JCEKS, secrets `Encrypted-AES/CBC...` et hachages des
   mots de passe sont relus). Les avertissements `legacy` dans les logs indiquent ce qui reste
   à migrer.
2. **Mots de passe des utilisateurs** : migration automatique à la connexion. Les comptes qui ne
   se connectent jamais gardent leur ancien hachage : un administrateur peut leur
   réinitialiser le mot de passe (`/user/resetPassword`). Une requête SQL permet de les repérer :
   `select username from db_user_credentials where one_way_hash_password not like '$argon2id$%'`.
3. **Fichiers de configuration** (agent `glu.agent.*Password`, console `console.*Password`,
   checksums) : régénérer la configuration avec l'outil de setup (`setup.sh -K` puis `-D`) ou
   remplacer les valeurs à la main :
   - mot de passe : `./bin/password-manager.sh -e` (dans l'agent) affiche la valeur
     `{AES256-GCM}...` à mettre dans la configuration ;
   - checksum : `./bin/password-manager.sh -c <keystore>` affiche `sha256:<hex>`.
   Une console 6.x pilote des agents 5.x et inversement pendant la transition (l'agent accepte
   les deux formats de checksum de `/config`).
4. **Keystores JKS / JCEKS** : ils restent utilisables. Pour les convertir en PKCS12 (keytool
   les signale comme « proprietary format ») :
   ```bash
   keytool -importkeystore -srckeystore agent.keystore -destkeystore agent.p12 -deststoretype PKCS12
   ```
   Avec PKCS12, le mot de passe de la clé est celui du keystore : mettre la même valeur dans
   `keyPassword` et `keystorePassword`. Recalculer ensuite le checksum (`-c` ci-dessus).
   Les certificats générés par glu 5.x sont signés en SHA1withRSA avec une clé RSA 2048 :
   les régénérer (`setup.sh -K`) est recommandé.
5. **Secrets chiffrés de la console** : les valeurs `Encrypted-AES/CBC/PKCS5Padding(...)` sont
   toujours déchiffrées. Pour profiter du chiffrement authentifié, les rechiffrer depuis la page
   « Encryption » de la console : elles deviennent `Encrypted-AES/GCM/NoPadding(...)`. Les
   nouvelles clés créées depuis cette page font 256 bits.
6. **Identifiants des modèles (`systemId`)** : les modèles déjà en base gardent leur identifiant
   SHA-1 (40 caractères). Le prochain chargement d'un modèle produit un identifiant SHA-256
   (64 caractères), même si son contenu n'a pas changé : une nouvelle version du modèle apparaît
   donc une fois dans l'historique. Les scripts externes qui supposent 40 caractères doivent
   être adaptés. La colonne `system_id` (255 caractères) n'a pas besoin de changer.

### Vérifications effectuées (cryptographie)

- `./gradlew test` : tous les tests passent, sauf les 2 tests connus qui échouent seulement en
  root (`TestFileSystem.testSafeOverwrite`, `TestShell.testRecurse`). Tests ajoutés : HMAC
  (vecteur RFC 4231), checksums, `ObfuscatedPasswordCodec` (y compris l'ancienne valeur de dev
  `nacEn92x8-1`), AES-GCM (refus d'une valeur altérée), relecture d'un keystore JCEKS et d'une
  valeur AES-CBC, Argon2id + anciens hachages SHA-1 et bcrypt, `/config` accepté avec les deux
  formats de checksum. `integrationTest` de la console : OK.
- `tutorial.sh` : l'agent n'accepte que TLS 1.3 / 1.2 (`openssl s_client` : TLSv1.3
  `TLS_AES_256_GCM_SHA384`, clé RSA 3072), modèle `hello-world` chargé (identifiant SHA-256),
  plan `deploy` exécuté, delta `ACCURATE`. Le hachage du compte `admin` remplacé à la main par
  un ancien hachage SHA-1 : la connexion fonctionne et le hachage est réécrit en Argon2id en base.
- Correction au passage : `DbUserCredentials.setPassword` affectait les champs directement, ce
  que le suivi des modifications de GORM 8 ne voit pas : le changement de mot de passe d'un
  utilisateur existant n'était pas enregistré. Les setters sont maintenant appelés.

### Remarques

- Les mots de passe des fichiers de configuration sont chiffrés avec une phrase de passe connue
  (`gluos2way`, dans le code) : c'est du brouillage qui évite de laisser les mots de passe en
  clair, pas une protection contre quelqu'un qui peut lire la configuration. Protéger ces
  fichiers par les droits du système reste nécessaire.
- Les valeurs `legacy` (SHA-1, AES-CBC, base64 mélangé, bcrypt) seront supprimées dans une
  version future, une fois les installations migrées.
- Clés de dev (`dev-keys`, utilisées par les tests et `tutorial.sh`) : régénérées en PKCS12,
  mot de passe `linkedin` pour les keystores et les clés (voir `dev-keys/key_generation.txt`).

## Points d'attention

- Le fichier `RESTLET-2.1.2-EPL-LICENSE.html` des packages porte encore l'ancienne version.
  La licence de Restlet 2.6 doit être vérifiée avant une release.
- `sigar` 1.6.4 (bibliothèque native de 2010) fonctionne encore avec Java 25 grâce à
  `--enable-native-access=ALL-UNNAMED`, mais n'est plus maintenue. Il faudra la remplacer
  à terme (par exemple par OSHI).
- La documentation Sphinx (`docs/manual`) n'a pas été mise à jour.
- Console : Spock et les jars Grails tournent sur Groovy 6 alors qu'ils sont prévus pour
  Groovy 5 (`groovy-callsite`, contrôle de version Spock désactivé). À revoir quand une version
  de Grails basée sur Groovy 6 sortira.
- Console : une base HSQLDB 1.8 existante (`database/prod`) est convertie automatiquement par
  HSQLDB 2.7 au premier démarrage. Faire une sauvegarde avant la mise à jour.
- Console : le client Restlet de la console utilise le Jetty 12.1 imposé par la BOM Spring Boot
  (l'agent et agent-cli utilisent le 12.0.39 de Restlet). Testé de bout en bout, mais à
  surveiller.
