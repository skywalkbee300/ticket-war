import { fireEvent,render,screen } from "@testing-library/react";
import { beforeEach,describe,it,expect,vi } from "vitest";
import { SeasonSeatPicker } from "./SeasonSeatPicker";
const api=vi.hoisted(()=>vi.fn());
vi.mock("@/shared/api",async original=>({...await original<typeof import("@/shared/api")>(),request:api}));
describe("season fixed seats",()=>{
  beforeEach(()=>api.mockReset());
  it("chooses one physical seat and confirms the verified plan",async()=>{
    api.mockResolvedValueOnce({referenceGameId:1,stadiumName:"잠실 야구장",fixedSeat:null,seats:[{seatId:101,section:"101구역",rowLabel:"A",seatNumber:1,available:true}]});
    api.mockResolvedValueOnce({fixedSeat:{homeTeam:"LG 트윈스",seasonYear:2026,stadiumName:"잠실 야구장",section:"101구역",rowLabel:"A",seatNumber:1}});
    render(<SeasonSeatPicker planCode="LG_SEASON_TICKET_MEMBERSHIP"/>);
    fireEvent.click(screen.getByRole("button",{name:"시즌권 고정 좌석 확인·선택"}));
    fireEvent.change(await screen.findByLabelText("시즌권 구역"),{target:{value:"101구역"}});
    fireEvent.change(screen.getByLabelText("시즌권 좌석"),{target:{value:"101"}});
    fireEvent.click(screen.getByRole("button",{name:"고정 좌석 확정"}));
    expect(await screen.findByText(/고정 좌석을 확정했습니다/)).toBeTruthy();
    expect(api).toHaveBeenLastCalledWith("/api/v1/memberships/season-pass/fixed-seat",{method:"POST",auth:true,body:{planCode:"LG_SEASON_TICKET_MEMBERSHIP",seatId:101}});
    expect(screen.queryByLabelText("시즌권 좌석")).toBeNull();
  });
});
