# Solo Grinding (Java web version)

The same site as the Next.js version, rebuilt with **Java Servlets + JSP + JDBC**, the stack from
Lesson 10, with a **MySQL** database. The Next.js version still uses its own SQLite file, so after
the one-time copy below the two sites no longer share data.

## Run it (IntelliJ)

1. **File > Open** this `java` folder. IntelliJ reads `pom.xml` and downloads the libraries
   (click the Maven reload button if it was already open).
2. Copy `db.properties.example` to `db.properties` and type your MySQL password in it.
3. **Once, before the first start**, to keep your old accounts and tasks: run
   `service.SqliteImport.main()`. It copies `../prisma/dev.db` into MySQL and leaves the file as it is.
4. Open `src/main/java/server/WebLauncher.java`, right-click it, choose **Run 'WebLauncher.main()'**.
5. Open <http://localhost:8080/>. Admin login: **admin / admin123**.

The `solo_grinding` database and its tables are created automatically. An empty database is filled
with levels, quests, achievements and the admin account.

Tests: right-click `src/test/java`, **Run 'All Tests'** (or `mvn test`). The tests cover the game
rules and the character shop, and run the engine end-to-end. They **wipe and recreate** `solo_grinding_test`.

## Pages that need a little JavaScript

- `webapp/js/pomodoro.js`: timer, lo-fi and YouTube music. Away from `/pomodoro` it becomes a mini
  player (press `i` to switch).
- `webapp/js/nav.js`: while the timer or music is on, and in the character shop, it changes pages
  without reloading, so the video keeps playing. Otherwise pages load normally.
- Character shop: trying something on is a link (`?look=...`); only Save and Buy change the database.
  The catalogue and prices are in `model/Wardrobe.java`, the pixel art in
  `design/sprites/hero/` (see the README there).

## How it is organised (MVC)

```
Browser -> AuthFilter -> Servlet (controller) -> Service (game rules) -> DAO (SQL) -> MySQL
                            |  request.setAttribute(...)
                            +-> forward -> JSP (view) -> HTML
```

| Package / folder | Role |
|---|---|
| `model` | Plain classes, one per table row (`User`, `Task`, `Guild` ...), and enums (`TaskType`, `GoalType` ...) |
| `dao` | All SQL. `BaseDAO` is the parent with the shared helpers; one DAO per table group |
| `service` | Game rules that need several DAOs: `GameService` (XP, quests, streaks, achievements, levels), `GuildService`, `AuthService`, `DbSetup` |
| `servlet` | Controllers. `BaseServlet` is the parent of all of them; `AuthFilter` checks the login on every request |
| `util` | `DBManager` (connection + transactions), `Rules` (the rules as pure functions), `MnTime` (Mongolia time) |
| `web` | Helpers the JSPs call as `${sg:...}`: pixel-art sprites, progress bars, dates |
| `src/main/webapp/WEB-INF/views` | JSP pages; `tags/` holds reusable pieces (page title, dialog, message box ...) |

## Where the OOP is

- **Abstract class + polymorphism:** `model.QuestGoal` with `CompleteNGoal`, `CompleteEarlyGoal`,
  `CompleteTypeGoal`, `ClearOverdueGoal`. `GameService` asks `goal.counts(completion)` for daily and
  guild quests alike, with no `if/else` on the goal type (see the comment at the top of `QuestGoal`).
- **Enum with a method per constant:** `model.ConditionType.valueOf(stats)` for achievements.
- **Inheritance:** every DAO extends `BaseDAO`; every servlet extends `BaseServlet`, which uses the
  template-method pattern (`doGet` calls the child's `get`).
- **Encapsulation:** model fields are private and set once in the constructor.

## Security

Passwords are bcrypt hashes. The login is a random session id in an HttpOnly, SameSite=Lax cookie
(also blocks forms posted from other sites). All SQL uses `PreparedStatement`. All user text in
JSPs goes through `<c:out>`, so names like `<script>` are shown, not run.

## Generated files (don't edit by hand)

| File | Made by |
|---|---|
| `src/main/java/web/SpriteData.java` | `python -P design/build-app-assets.py` (from the repository root) |
| `src/main/webapp/scene/*.png` | `python -P design/build-login-scene.py` |
| `src/main/webapp/css/app.css` | `npm run css:java`, from `css-src/app.css`. Run it after adding new CSS classes to a JSP |
