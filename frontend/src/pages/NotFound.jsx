import { Link } from "react-router-dom";

export default function NotFound() {
  return (
    <main className="page">
      <div className="card empty">
        <h1>Page not found</h1>
        <p className="muted">That link does not exist on UPB Unify.</p>
        <Link className="btn" to="/">
          Back home
        </Link>
      </div>
    </main>
  );
}
