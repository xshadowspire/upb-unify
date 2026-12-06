// Same rule as PasswordConstraintValidator on the server, checked here so the form answers at once.
export const PASSWORD_HINT = "8 to 64 characters, with an uppercase letter and a digit.";

export function passwordProblem(password) {
  const length = [...password].length;
  if (length < 8) return "The password needs at least 8 characters.";
  if (length > 64) return "The password can have at most 64 characters.";
  // BCrypt reads only 72 bytes, and letters like ă or ș take two.
  if (new TextEncoder().encode(password).length > 72) return "The password is too long: letters like ă or ș count double.";
  if (!/\p{Lu}/u.test(password)) return "The password needs an uppercase letter.";
  if (!/\p{Nd}/u.test(password)) return "The password needs a digit.";
  return "";
}
