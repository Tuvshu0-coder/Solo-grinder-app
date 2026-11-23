import { randomBytes } from "crypto";
import bcrypt from "bcryptjs";
import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { prisma } from "./db";
import { DAY } from "./time";
import { ensureDailyQuests, runMaintenance } from "./game";

const COOKIE = "sg_session";
const SESSION_MS = 30 * DAY;

export async function createSession(userId: number) {
  const id = randomBytes(32).toString("hex");
  const expiresAt = new Date(Date.now() + SESSION_MS);
  await prisma.session.create({ data: { id, userId, expiresAt } });
  (await cookies()).set(COOKIE, id, {
    httpOnly: true,
    sameSite: "lax",
    secure: process.env.NODE_ENV === "production",
    expires: expiresAt,
    path: "/",
  });
}

export async function destroySession() {
  const jar = await cookies();
  const id = jar.get(COOKIE)?.value;
  if (id) await prisma.session.deleteMany({ where: { id } });
  jar.delete(COOKIE);
}

// Login / sign-up run in route handlers (src/app/api/auth/*) behind plain HTML form posts, so the
// browser does a full page load to the next page. As server actions, the client-side router
// navigation was often cut off in `next dev` by the Fast Refresh rebuild of the not-yet-compiled
// target page: the session was created but the user stayed on the form.
// Each function returns where to send the browser next.

const flash = (path: string, kind: "err" | "msg", text: string) => `${path}?${kind}=${encodeURIComponent(text)}`;

export async function loginWith(username: string, password: string): Promise<string> {
  const user = await prisma.user.findUnique({ where: { username } });
  if (!user || !(await bcrypt.compare(password, user.password))) return flash("/login", "err", "Wrong username or password.");
  if (user.isSuspended) return flash("/login", "err", "Your account is suspended.");
  await createSession(user.id);
  return user.role === "ADMIN" ? "/admin" : "/";
}

export async function registerWith(username: string, password: string): Promise<string> {
  if (!/^[a-zA-Z0-9_]{3,20}$/.test(username))
    return flash("/register", "err", "Username must be 3–20 characters (latin letters, digits, _).");
  if (password.length < 6) return flash("/register", "err", "Password must be at least 6 characters.");
  if (await prisma.user.findUnique({ where: { username } })) return flash("/register", "err", "That username is taken.");
  const user = await prisma.user.create({ data: { username, password: await bcrypt.hash(password, 10) } });
  await createSession(user.id);
  return "/welcome";
}

export async function currentUser() {
  const id = (await cookies()).get(COOKIE)?.value;
  if (!id) return null;
  const session = await prisma.session.findUnique({ where: { id }, include: { user: true } });
  if (!session || session.expiresAt < new Date() || session.user.isSuspended) return null;
  return session.user;
}

/** For every logged-in page: runs the lazy nightly job and assigns today's quests (section 10, step 1). */
export async function requireUser() {
  const user = await currentUser();
  if (!user) redirect("/login");
  await runMaintenance();
  if (user.role === "STUDENT") await ensureDailyQuests(user.id);
  return prisma.user.findUniqueOrThrow({ where: { id: user.id }, include: { level: true } });
}

export async function requireAdmin() {
  const user = await currentUser();
  if (!user) redirect("/login");
  if (user.role !== "ADMIN") redirect("/");
  await runMaintenance();
  return user;
}
