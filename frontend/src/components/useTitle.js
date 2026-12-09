import { useEffect } from "react";

const SITE = "UPB Unify";
// The home page's title, from index.html: a page puts it back when it closes.
const HOME_TITLE = document.title;

// The page's title in the tab and in search results. noindex keeps a page that doesn't exist out of
// search engines: Netlify answers every URL with 200, so the status code can't say it.
export default function useTitle(title, { noindex = false } = {}) {
  useEffect(() => {
    if (!title) return undefined;
    document.title = `${title} · ${SITE}`;
    let robots;
    if (noindex) {
      robots = document.createElement("meta");
      robots.name = "robots";
      robots.content = "noindex";
      document.head.append(robots);
    }
    return () => {
      document.title = HOME_TITLE;
      robots?.remove();
    };
  }, [title, noindex]);
}
