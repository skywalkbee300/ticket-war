const teams = [
  { name: "두산 베어스", logo: "ob", aliases: ["두산"] },
  { name: "LG 트윈스", logo: "lg", aliases: ["LG"] },
  { name: "SSG 랜더스", logo: "sk", aliases: ["SSG"] },
  { name: "kt wiz", logo: "kt", aliases: ["KT", "KT 위즈", "kt 위즈"] },
  { name: "키움 히어로즈", logo: "wo", aliases: ["키움"] },
  { name: "삼성 라이온즈", logo: "ss", aliases: ["삼성"] },
  { name: "롯데 자이언츠", logo: "lt", aliases: ["롯데"] },
  { name: "KIA 타이거즈", logo: "ht", aliases: ["KIA"] },
  { name: "한화 이글스", logo: "hh", aliases: ["한화"] },
  { name: "NC 다이노스", logo: "nc", aliases: ["NC"] },
];

export function getKboTeamLogo(name: string): string | null {
  const normalized = name.trim().toLowerCase();
  const team = teams.find((item) => [item.name, ...item.aliases].some((alias) => alias.toLowerCase() === normalized));
  return team ? `/team-logos/${team.logo}.png` : null;
}
