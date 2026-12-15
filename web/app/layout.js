import "./globals.css";

export const metadata = {
  title: "Relay Desk — WhatsApp AI Workspace",
  description: "A workspace for WhatsApp conversations, AI assistance and customer support.",
};

export default function RootLayout({ children }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
