// Marks a customer who has completed at least one visit (and so gets repeat-customer offers)
export function RepeatBadge() {
  return (
    <span className="rounded-full border border-accent-line bg-accent-soft px-2 py-0.5 text-xs text-accent">
      Repeat
    </span>
  )
}