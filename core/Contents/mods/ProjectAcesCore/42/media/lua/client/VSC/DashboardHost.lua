require "VSC/Dashboard"
VSC.DashboardHost={}
function VSC.DashboardHost.bind(HUD)
    local D=VSC.Dashboard
    HUD.createChildren=D.createChildren
    HUD.onGainJoypadFocus=function(self,data)self.joypadData=data;D.padSelect(self,self.padIndex or 7)end
    HUD.onLoseJoypadFocus=function(self,data)self.joypadData=nil;for _,b in pairs(self.buttons)do b.joypadFocused=false end end
    HUD.onJoypadDown=D.padDown
    HUD.onJoypadDirLeft=function(self)D.padMove(self,-1)end
    HUD.onJoypadDirRight=function(self)D.padMove(self,1)end
    HUD.onJoypadDirUp=function(self)D.padMove(self,-1)end
    HUD.onJoypadDirDown=function(self)D.padMove(self,1)end
    -- Native UIElement draws children between prerender and render. Paint the
    -- opaque panel before its buttons, including their current labels/state.
    HUD.prerender=D.render
    HUD.render=function()end
    -- Bottom anchoring replaces free vertical dragging. Data continue updating
    -- while folded; only the presentation changes.
    HUD.onMouseDown=function()return false end
    local panel
    local function update()
        local player=getPlayer and getPlayer();local vehicle=player and player:getVehicle()
        for n=0,(getNumActivePlayers and getNumActivePlayers() or 1)-1 do VSC.DashboardGuard.step(n) end
        local active=vehicle and not VSC.DetachedBodies.profile(vehicle) and vehicle:getDriver()==player and VSC.Registry.get(vehicle) and VSC.Runtime.vehicleId==vehicle:getId()
        if active and not panel then
            panel=HUD:new(0,0,552,121);panel:initialise();panel:addToUIManager();D.panel=panel
        end
        if panel then
            panel:setVisible(active~=nil and active~=false)
            if active then D.step(panel)
            else
                if panel.joypadData and setJoypadFocus then setJoypadFocus(panel.playerNum,nil)end
                if panel.conditionPanel then panel.conditionPanel:setVisible(false) end
                if panel.menuPanel then panel.menuPanel:setVisible(false)end
                D.data=nil;D.vehicle=nil;D.nextSnapshot=nil
            end
        end
    end
    Events.OnTick.Add(update)
    D.update=update
end
return VSC.DashboardHost
