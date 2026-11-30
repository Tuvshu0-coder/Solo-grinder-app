import type { Metadata } from "next";
import localFont from "next/font/local";
import "./globals.css";

// Departure Mono — SIL Open Font License 1.1, © Helena Zhang (see ./fonts/DepartureMono-OFL.txt)
const pixel = localFont({
  src: "./fonts/DepartureMono-Regular.woff2",
  variable: "--font-pixel",
  display: "block",
  adjustFontFallback: false,
});

// Frick — SIL OFL 1.1, Dennis Grauel (see ./fonts/Frick-OFL.txt). Regular text; capitals only.
const text = localFont({
  src: "./fonts/Frick0.3-Regular.woff2",
  variable: "--font-text",
  display: "swap",
  adjustFontFallback: false,
});

// Super Mario 256 — fsuarez913 (see ./fonts/SuperMario256-LICENSE.txt). Big text; capitals only.
const title = localFont({
  src: "./fonts/SuperMario256.ttf",
  variable: "--font-title",
  display: "swap",
  adjustFontFallback: false,
  declarations: [{ prop: "unicode-range", value: "U+0020-0025,U+0027-005F,U+0061-007A,U+007C,U+00A0,U+2019,U+201D" }],
});

export const metadata: Metadata = {
  title: "Solo Grinding",
  description: "Turn your coursework into a game",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <body className={`${pixel.variable} ${text.variable} ${title.variable} min-h-screen`}>{children}</body>
    </html>
  );
}
