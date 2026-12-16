import { useState } from "react";
import { getKboTeamLogo } from "../model/kbo-teams";

interface HomeTeamChoiceProps {
  team: string;
  selected: boolean;
  onSelect: () => void;
}

export function HomeTeamChoice({ team, selected, onSelect }: HomeTeamChoiceProps) {
  const logo = getKboTeamLogo(team);
  const [imageFailed, setImageFailed] = useState(false);
  return (
    <button type="button" aria-pressed={selected} className="team-choice" onClick={onSelect}>
      {logo && !imageFailed ? <img src={logo} alt="" width={44} height={44} className="team-choice-logo" onError={() => setImageFailed(true)} /> : null}
      <span className="team-choice-name">{team}</span>
      {selected ? <svg aria-hidden="true" viewBox="0 0 16 16" className="team-choice-check"><path d="m3 8 3 3 7-7" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg> : null}
    </button>
  );
}
