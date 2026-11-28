require "Vehicles/ISUI/ISVehicleMenu"
VSC=VSC or {}
VSC.VehicleMenuCompat={}
local C=VSC.VehicleMenuCompat
-- ISContextMenu supplies target + ten parameters even to one-argument Java methods.
-- Match the Java callback itself, never an English label or a vehicle script name.
local function reloadOne(scriptName)
    reloadVehicleTextures(scriptName)
end
function C.patch(context,seen)
    if not context then return end
    seen=seen or {}
    if seen[context] then return end
    seen[context]=true
    for _,option in pairs(context.options or {}) do
        if reloadVehicleTextures and option.onSelect==reloadVehicleTextures then option.onSelect=reloadOne end
        if option.subOption and context.getSubMenu then
            C.patch(context:getSubMenu(option.subOption),seen)
        end
    end
end
-- Requiring the vanilla menu above registers it first; patch its completed options.
Events.OnFillWorldObjectContextMenu.Add(function(player,context) C.patch(context) end)
