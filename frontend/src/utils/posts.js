// Material kinds from the server (V12), with the words the page shows for them.
export const MATERIAL_KINDS = { LECTURE: "Lecture", LAB: "Lab", SEMINAR: "Seminar", EXAM: "Exam", OTHER: "Other" };

/** The materials that match every filter that is set; an empty filter ("") lets everything through. */
export function filterMaterials(posts, { year = "", semester = "", kind = "", course = "" }) {
  return posts.filter(
    ({ material }) =>
      (!year || material.studyYear === Number(year)) &&
      (!semester || material.semester === Number(semester)) &&
      (!kind || material.kind === kind) &&
      (!course || material.courseName === course),
  );
}

/** Course names for the library's filter, each once, in alphabetical order. */
export function courseNames(posts) {
  return [...new Set(posts.map((post) => post.material.courseName))].sort((a, b) => a.localeCompare(b));
}
