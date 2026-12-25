-- Solo Grinding database schema (MySQL). Same tables and columns as the Next.js app's Prisma
-- schema. Dates are stored as epoch milliseconds (BIGINT), booleans as 0/1.
-- Run by service.DbSetup on every start; IF NOT EXISTS leaves existing tables alone.
-- utf8mb4_0900_bin = case-sensitive: "Bob" and "bob" are different usernames.
-- Parent tables come first because of the foreign keys.

CREATE TABLE IF NOT EXISTS `Level` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `minXp` INT NOT NULL,
    `rank` VARCHAR(32) NOT NULL
);
CREATE TABLE IF NOT EXISTS `User` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL,
    `password` VARCHAR(100) NOT NULL,
    `role` VARCHAR(16) NOT NULL DEFAULT 'STUDENT',
    `levelId` INT NOT NULL DEFAULT 1,
    `totalXp` INT NOT NULL DEFAULT 0,
    `streak` INT NOT NULL DEFAULT 0,
    `lastActiveDate` VARCHAR(10),
    `guildLeftAt` BIGINT,
    `isSuspended` BOOLEAN NOT NULL DEFAULT FALSE,
    `createdAt` BIGINT NOT NULL,
    `avatar` TEXT,                      -- used by the Next.js character shop
    `coins` INT NOT NULL DEFAULT 0,     -- used by the Next.js character shop
    `hp` INT NOT NULL DEFAULT 50,       -- health, 0..Rules.MAX_HP (older databases: DbSetup.addHealthColumns)
    `hpCheckedDay` VARCHAR(10),         -- Mongolia day the idle drain last ran
    `fainted` BOOLEAN NOT NULL DEFAULT FALSE, -- HP hit 0: the dashboard says so once
    UNIQUE KEY `User_username_key` (`username`),
    FOREIGN KEY (`levelId`) REFERENCES `Level` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `Session` (
    `id` VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL PRIMARY KEY,
    `userId` INT NOT NULL,
    `expiresAt` BIGINT NOT NULL,
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `Subject` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `userId` INT NOT NULL,
    `name` TEXT NOT NULL,
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `Task` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `subjectId` INT NOT NULL,
    `title` TEXT NOT NULL,
    `type` VARCHAR(16) NOT NULL,
    `deadline` BIGINT NOT NULL,
    `createdAt` BIGINT NOT NULL,
    `completedAt` BIGINT,
    `status` VARCHAR(16) NOT NULL DEFAULT 'TODO',
    `multiplier` DOUBLE,
    `xpEarned` INT NOT NULL DEFAULT 0,
    `deadlineEdited` BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (`subjectId`) REFERENCES `Subject` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `XpLog` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `userId` INT NOT NULL,
    `source` VARCHAR(16) NOT NULL,
    `sourceId` INT,
    `xpAmount` INT NOT NULL,
    `createdAt` BIGINT NOT NULL,
    KEY `XpLog_userId_createdAt_idx` (`userId`, `createdAt`),
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `QuestTemplate` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `title` TEXT NOT NULL,
    `goalType` VARCHAR(20) NOT NULL,
    `taskType` VARCHAR(16),
    `targetValue` INT NOT NULL,
    `xpReward` INT NOT NULL,
    `isActive` BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS `DailyQuest` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `userId` INT NOT NULL,
    `templateId` INT NOT NULL,
    `questDate` VARCHAR(10) NOT NULL,
    `progress` INT NOT NULL DEFAULT 0,
    `isCompleted` BOOLEAN NOT NULL DEFAULT FALSE,
    KEY `DailyQuest_userId_questDate_idx` (`userId`, `questDate`),
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (`templateId`) REFERENCES `QuestTemplate` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `Achievement` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `name` TEXT NOT NULL,
    `description` TEXT NOT NULL,
    `conditionType` VARCHAR(20) NOT NULL,
    `threshold` INT NOT NULL,
    `xpReward` INT NOT NULL
);
CREATE TABLE IF NOT EXISTS `UserAchievement` (
    `userId` INT NOT NULL,
    `achievementId` INT NOT NULL,
    `unlockedAt` BIGINT NOT NULL,
    PRIMARY KEY (`userId`, `achievementId`),
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (`achievementId`) REFERENCES `Achievement` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `Guild` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `name` TEXT NOT NULL,
    `inviteCode` VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL,
    `createdAt` BIGINT NOT NULL,
    UNIQUE KEY `Guild_inviteCode_key` (`inviteCode`)
);
CREATE TABLE IF NOT EXISTS `GuildMember` (
    `guildId` INT NOT NULL,
    `userId` INT NOT NULL,
    `role` VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    `joinedAt` BIGINT NOT NULL,
    PRIMARY KEY (`guildId`, `userId`),
    UNIQUE KEY `GuildMember_userId_key` (`userId`),
    FOREIGN KEY (`guildId`) REFERENCES `Guild` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE TABLE IF NOT EXISTS `GuildQuest` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `guildId` INT NOT NULL,
    `title` TEXT NOT NULL,
    `goalType` VARCHAR(20) NOT NULL,
    `taskType` VARCHAR(16),
    `targetValue` INT NOT NULL,
    `progress` INT NOT NULL DEFAULT 0,
    `weekStart` VARCHAR(10) NOT NULL,
    `isCompleted` BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE KEY `GuildQuest_guildId_weekStart_key` (`guildId`, `weekStart`),
    FOREIGN KEY (`guildId`) REFERENCES `Guild` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- Next.js character shop purchases (the Java pages don't use this table yet).
CREATE TABLE IF NOT EXISTS `OwnedItem` (
    `userId` INT NOT NULL,
    `itemId` VARCHAR(100) NOT NULL,
    `boughtAt` BIGINT NOT NULL,
    PRIMARY KEY (`userId`, `itemId`),
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- AI quiz: Gemini writes 5 questions from a photo of the student's homework.
-- questions = JSON with the correct answers. Only the server reads it, the page never gets the answers early.
-- answers = what the student picked, e.g. "0,2,1,3,0" (NULL until the quiz is sent in).
CREATE TABLE IF NOT EXISTS `Quiz` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `userId` INT NOT NULL,
    `subjectId` INT NOT NULL,
    `topic` VARCHAR(100) NOT NULL,
    `questions` TEXT NOT NULL,
    `answers` VARCHAR(32),
    `status` VARCHAR(8) NOT NULL DEFAULT 'OPEN',
    `score` INT,
    `xpEarned` INT NOT NULL DEFAULT 0,
    `createdAt` BIGINT NOT NULL,
    KEY `Quiz_userId_createdAt_idx` (`userId`, `createdAt`),
    FOREIGN KEY (`userId`) REFERENCES `User` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (`subjectId`) REFERENCES `Subject` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- Homework photos sent from a phone (HomeworkServlet / SnapServlet). JPEGs, already shrunk on the phone.
CREATE TABLE IF NOT EXISTS `HomeworkPhoto` (
    `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `taskId` INT NOT NULL,
    `image` MEDIUMBLOB NOT NULL,
    `createdAt` BIGINT NOT NULL,
    FOREIGN KEY (`taskId`) REFERENCES `Task` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- The secret in the QR code: lets a phone add photos to ONE task for a few minutes, without logging in.
CREATE TABLE IF NOT EXISTS `PhotoLink` (
    `token` VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL PRIMARY KEY,
    `taskId` INT NOT NULL,
    `expiresAt` BIGINT NOT NULL,
    FOREIGN KEY (`taskId`) REFERENCES `Task` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- The AI's latest verdict on a homework task. Homework can only be finished when verified = 1.
CREATE TABLE IF NOT EXISTS `HomeworkCheck` (
    `taskId` INT NOT NULL PRIMARY KEY,
    `verified` BOOLEAN NOT NULL,
    `reason` TEXT NOT NULL,
    `checkedAt` BIGINT NOT NULL,
    FOREIGN KEY (`taskId`) REFERENCES `Task` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
-- The AI-made quiz for a verified homework task. score stays NULL until the one attempt is sent.
CREATE TABLE IF NOT EXISTS `HomeworkQuiz` (
    `taskId` INT NOT NULL PRIMARY KEY,
    `questions` TEXT NOT NULL,
    `score` INT,
    `takenAt` BIGINT,
    FOREIGN KEY (`taskId`) REFERENCES `Task` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
);
