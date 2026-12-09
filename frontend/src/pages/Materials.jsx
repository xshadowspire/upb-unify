import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { BookOpen } from "lucide-react";
import { facultiesApi, postsApi } from "../api/client";
import PostList from "../components/PostList";
import { Alert, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { MATERIAL_KINDS, courseNames, filterMaterials } from "../utils/posts";
import useTitle from "../components/useTitle";

const NO_FILTERS = { course: "", year: "", semester: "", kind: "" };

// A faculty's materials library: every material from its communities, filtered in the page.
export default function Materials() {
  const { slug } = useParams();
  const { user } = useAuth();
  const [posts, setPosts] = useState(null);
  const [faculty, setFaculty] = useState(null);
  const [filters, setFilters] = useState(NO_FILTERS);
  const [error, setError] = useState("");
  useTitle(faculty ? `Materials · ${faculty.name}` : "Materials");

  useEffect(() => {
    setPosts(null);
    setFilters(NO_FILTERS);
    setError("");
    postsApi.materials(slug).then(setPosts).catch((err) => setError(err.message));
    facultiesApi
      .list()
      .then((all) => setFaculty(all.find((item) => item.slug === slug) || null))
      .catch(() => setFaculty(null));
  }, [slug]);

  async function vote(postId, voteType) {
    try {
      const result = await postsApi.vote(postId, voteType);
      setPosts((current) => current.map((post) => (post.id === postId ? { ...post, ...result } : post)));
    } catch (err) {
      setError(err.message);
    }
  }

  const setFilter = (name) => (event) => setFilters((current) => ({ ...current, [name]: event.target.value }));
  const shown = posts ? filterMaterials(posts, filters) : [];
  const filtered = Object.values(filters).some(Boolean);

  return (
    <main id="main" className="shell page page-narrow">
      <p className="text-sm text-muted">{faculty ? faculty.code : slug.toUpperCase()}</p>
      <h1 className="mt-1">Materials{faculty ? ` · ${faculty.name}` : ""}</h1>
      <p className="mt-2 text-muted">Courses, labs, seminars and exams from every community of the faculty.</p>
      {error && <Alert className="mt-4">{error}</Alert>}

      {posts && posts.length > 0 && (
        <form className="panel panel-pad mt-6" onSubmit={(event) => event.preventDefault()} aria-label="Filter materials">
          <div className="field">
            <label htmlFor="course">Course</label>
            <select id="course" className="input" value={filters.course} onChange={setFilter("course")}>
              <option value="">All courses</option>
              {courseNames(posts).map((course) => (
                <option key={course} value={course}>
                  {course}
                </option>
              ))}
            </select>
          </div>
          <div className="field-row">
            <div className="field">
              <label htmlFor="year">Year</label>
              <select id="year" className="input" value={filters.year} onChange={setFilter("year")}>
                <option value="">All years</option>
                {[1, 2, 3, 4, 5, 6].map((year) => (
                  <option key={year} value={year}>
                    Year {year}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="semester">Semester</label>
              <select id="semester" className="input" value={filters.semester} onChange={setFilter("semester")}>
                <option value="">Both semesters</option>
                <option value="1">Semester 1</option>
                <option value="2">Semester 2</option>
              </select>
            </div>
            <div className="field">
              <label htmlFor="kind">Kind</label>
              <select id="kind" className="input" value={filters.kind} onChange={setFilter("kind")}>
                <option value="">All kinds</option>
                {Object.entries(MATERIAL_KINDS).map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {filtered && (
            <div className="form-actions">
              <button className="btn btn-ghost btn-sm" type="button" onClick={() => setFilters(NO_FILTERS)}>
                Clear filters
              </button>
            </div>
          )}
        </form>
      )}

      <section className="mt-6" aria-label="Materials">
        <PostList
          posts={shown}
          loading={!posts && !error}
          user={user}
          onVote={vote}
          empty={
            <EmptyState icon={BookOpen}>
              {filtered ? "No materials match these filters." : "No materials yet. Post one as Material in a community of the faculty."}
            </EmptyState>
          }
        />
      </section>
    </main>
  );
}
