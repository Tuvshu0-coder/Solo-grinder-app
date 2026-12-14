import { destroySession } from "@/lib/auth";
import { crossSite, seeOther } from "../shared";

export async function POST(req: Request) {
  if (crossSite(req)) return new Response("Forbidden", { status: 403 });
  await destroySession();
  return seeOther("/login");
}
