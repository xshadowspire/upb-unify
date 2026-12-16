// userflow §8.1: the reasons a student picks from; the server knows the same five.
export const REASONS = [
  ["SPAM", "Spam or advertising"],
  ["HARASSMENT", "Harassment or hate"],
  ["INAPPROPRIATE", "Inappropriate content"],
  ["OFF_TOPIC", "Off topic"],
  ["OTHER", "Something else"],
];

const LABELS = Object.fromEntries(REASONS);

// A queue row's reasons, most frequent first: { SPAM: 3, OTHER: 1 } -> "3× Spam or advertising, 1× Something else".
export function reportSummary(reasons) {
  return Object.entries(reasons)
    .sort(([, a], [, b]) => b - a)
    .map(([reason, count]) => `${count}× ${LABELS[reason] ?? reason}`)
    .join(", ");
}
