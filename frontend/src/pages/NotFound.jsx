import { Link } from "react-router-dom";
import { Compass } from "lucide-react";
import useTitle from "../components/useTitle";

export default function NotFound() {
  useTitle("Page not found", { noindex: true });
  return (
    <main id="main" className="shell page page-narrow">
      <div className="panel">
        <div className="empty">
          <Compass size={32} strokeWidth={1.75} aria-hidden="true" />
          <h1 className="text-fg">Page not found</h1>
          <p>This link does not lead anywhere on UPB Unify. It may have been deleted or mistyped.</p>
          <Link className="btn btn-secondary mt-2" to="/">
            Back to the feed
          </Link>
        </div>
      </div>
    </main>
  );
}
