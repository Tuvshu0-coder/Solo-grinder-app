import Link from "next/link";
import { Flash, type SP } from "./ui";

export function AuthForm({
  title,
  action,
  submit,
  alt,
  searchParams,
}: {
  title: string;
  action: string; // route handler URL; a plain post so the browser does a full page load
  submit: string;
  alt: { href: string; text: string; link: string };
  searchParams: SP;
}) {
  return (
    <main className="scene flex min-h-screen items-center justify-center px-4">
      <div className="scene-text w-full max-w-[450px]">
        <div className="mb-6 text-center">
          <img src="/scene/logo.svg" alt="Solo Grinding" width="203" height="66" className="logo logo-big" />
          <p className="m-0 mt-2">Finish your work early. Level up. Carry your guild.</p>
        </div>
        <h1 className="scene-rule">{title}</h1>
        <Flash searchParams={searchParams} />
        <form action={action} method="post" className="grid gap-5">
          <div>
            <label className="scene-label" htmlFor="username">Username</label>
            <input id="username" name="username" className="scene-input" required autoComplete="username" />
          </div>
          <div>
            <label className="scene-label" htmlFor="password">Password</label>
            <input id="password" name="password" type="password" className="scene-input" required autoComplete={action.endsWith("register") ? "new-password" : "current-password"} />
          </div>
          <button className="btn-sec mt-2 w-full">{submit}</button>
        </form>
        <p className="mt-6 text-center">
          {alt.text}{" "}
          <Link href={alt.href} className="underline">{alt.link}</Link>
        </p>
      </div>
    </main>
  );
}
