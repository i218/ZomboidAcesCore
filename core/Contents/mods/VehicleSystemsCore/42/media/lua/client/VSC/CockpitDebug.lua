require "VSC/MenuModel"
require 'VSC/ModelVisibility'
require 'VSC/Registry'
VSC.CockpitDebug={}
local D,V=VSC.CockpitDebug,VSC.ModelVisibility
function D.allowed(vehicle)
 local p=getPlayer();return isDebugEnabled() and p and p:getVehicle()==vehicle and VSC.Registry.get(vehicle)~=nil
end
function D.reset()
 for part in pairs(D.masked or {})do V.mask(part,nil)end
 D.masked={};D.hidden={};D.vehicle=nil
end
function D.apply(vehicle)
 for part in pairs(D.masked or {})do V.mask(part,nil)end;D.masked={}
 local definition=VSC.Registry.get(vehicle);local masks={}
 for _,group in ipairs(definition and definition.debugVisualLayers or {})do
  if D.hidden[group.id]then for _,entry in ipairs(group.models)do
   local part=vehicle:getPartById(entry.part)
   if part then
    local mask=masks[part] or {models={}};masks[part]=mask
    if entry.model then mask.models[entry.model]=true else mask.all=true end
   end
  end end
 end
 for part,mask in pairs(masks)do if V.mask(part,mask)then D.masked[part]=true end end
end
function D.toggle(vehicle,id)
 if not D.allowed(vehicle)then return end
 if D.vehicle~=vehicle then D.reset();D.vehicle=vehicle end
 D.hidden[id]=not D.hidden[id];D.apply(vehicle)
end
function D.menu(context,player)
 local v=player and player:getVehicle();local d=v and VSC.Registry.get(v)
 if not d or not d.debugVisualLayers or not D.allowed(v)then return end
 local row=context:addOption(getText('UI_VSC_DebugCockpitLayers'),nil,nil)
 local sub=VSC.MenuModel.submenu(context);context:addSubMenu(row,sub)
 for _,g in ipairs(d.debugVisualLayers)do
  local option=sub:addOption(getText(g.label),v,D.toggle,g.id)
  option.checkMark=not (D.vehicle==v and D.hidden[g.id])
 end
 sub:addOption(getText('UI_VSC_DebugRestoreLayers'),nil,D.reset)
end
D.reset()
Events.OnTick.Add(function()if D.vehicle and not D.allowed(D.vehicle)then D.reset()end end)
if Events.OnMainMenuEnter then Events.OnMainMenuEnter.Add(D.reset)end
return D
