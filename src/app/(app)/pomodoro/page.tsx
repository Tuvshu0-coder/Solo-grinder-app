import { PageTitle } from "@/components/ui";

// The timer itself lives in the student layout so it keeps running on other pages.
export default function PomodoroPage() {
  return (
    <PageTitle sub="Pick your focus time and study without skipping your breaks.">
      Pomodoro
    </PageTitle>
  );
}
