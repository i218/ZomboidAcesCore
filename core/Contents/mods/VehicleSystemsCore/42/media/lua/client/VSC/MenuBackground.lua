require 'VSC/MenuBackgroundFrames'
require 'VSC/MenuAudioLease'
VSC=VSC or {}
local F=VSC.MenuBackgroundFrames
local B={textures={}}
VSC.MenuBackground=B
-- MusicCombined includes the native room/weather background. Select its Loading
-- state while drawing our menu; leave SFX and UI controls untouched.
local channels={'Music','Sound'}
local lease=VSC.MenuAudioLease
local function musicState(manager)
 local ok,value=pcall(function()
  local list=manager:getFMODParameters().parameterList
  for i=0,list:size()-1 do
   local p=list:get(i);if p:getName()=='MusicState' then return p:calculateCurrentValue() end
  end
 end)
 return ok and value or nil
end
function B.restoreMenuState()
 local manager=B.musicStateOwner
 if manager then
  local current=musicState(manager)
  if current==nil or current==1 then manager:setMusicState('MainMenu') end
 end
 B.musicStateOwner=nil
end
local function optionVolume(name)
 local core=getCore()
 local getter=core['getOption'..name..'Volume']
 return getter and getter(core)/10 or nil
end
function B.audio(muted)
 local manager=getSoundManager and getSoundManager()
 if muted and not manager then return end
 -- Restore the manager we actually muted, never transfer stale settings to a new world.
 if B.audioManager and (not muted or B.audioManager~=manager) then
  local owned=B.audioManager
  for _,name in ipairs(channels)do
   local saved=B.volumes[name]
   local option=optionVolume(name)
   if option~=nil and option~=B.optionVolumes[name]then saved=option end
   if (name=='Music' or B.legacyVolumeMute) and owned['get'..name..'Volume'](owned)==0 then owned['set'..name..'Volume'](owned,saved) end
  end
  if B.legacyVolumeMute and owned:isUiSoundMuted() then owned:setUiSoundMuted(B.uiMuted==true) end
  B.legacyVolumeMute=nil
  B.volumes=nil;B.optionVolumes=nil;B.uiMuted=nil;B.audioManager=nil
  lease.clear()
 end
 if muted then
  local acquiring=B.audioManager~=manager
  B.audioManager=manager
  B.volumes=B.volumes or {}
  B.optionVolumes=B.optionVolumes or {}
  if B.uiMuted==nil then B.uiMuted=manager:isUiSoundMuted() end
  for _,name in ipairs(channels)do
   local value=manager['get'..name..'Volume'](manager)
   local option=optionVolume(name)
   -- Track volume edits made in options while the background is visible.
   if B.volumes[name]==nil or value~=0 then B.volumes[name]=value end
   if option~=nil and B.optionVolumes[name]~=nil and option~=B.optionVolumes[name]then B.volumes[name]=option end
   B.optionVolumes[name]=option
  end
  if not lease.save(manager,B.volumes,B.optionVolumes,B.uiMuted) then B.audio(false);B.restoreMenuState();return end
  if acquiring or B.musicStateOwner~=manager then manager:setMusicState('Loading');B.musicStateOwner=manager end
  if manager:getMusicVolume()~=0 then manager:setMusicVolume(0) end
 else
  B.restoreMenuState()
 end
end

function B.frame(elapsed)
 local t=math.max(0,elapsed)%F.duration
 for i,duration in ipairs(F.durations)do
  if t<duration then return i end
  t=t-duration
 end
 return 1
end

function B.bounds(width,height)
 local scale=math.max(width/F.width,height/F.height)
 local w,h=F.width*scale,F.height*scale
 return (width-w)/2,(height-h)/2,w,h
end

-- Texture handles may exist while their asynchronous GPU upload is pending.
-- Never present an unready animation frame or expose the stock background between frames.
function B.ready(texture)return texture and not texture:isDestroyed() and texture:isReady()end
function B.loadFrames()
 local cursor=B.frameRequests or 0
 for i=cursor+1,math.min(cursor+4,#F.durations)do
  B.textures[i]=getTexture(string.format('media/ui/VSCMenuBackground/%03d.png',i))
  B.frameRequests=i
 end
 if B.frameRequests~=#F.durations then return false end
 for i=1,#F.durations do
  if not B.ready(B.textures[i])then return false end
 end
 return true
end
function B.draw(main)
 if main.inGame or not main:getIsVisible() then B.audio(false);return end
 if not VSC.Settings.mainMenuBrand() then B.audio(false);return end
 local now=getTimestampMs()
 local complete=B.started or B.loadFrames()
 if complete then B.started=B.started or now end
 local index=B.started and B.frame(now-B.started)or 1
 local texture=B.textures[index]
 if B.ready(texture)then B.lastReady=texture else texture=B.lastReady end
 if not B.ready(texture)then texture=nil end
 B.audio(VSC.Settings.muteMenuBackground())
 local core=getCore()
 local width,height=core:getScreenWidth(),core:getScreenHeight()
 local x,y,w,h=B.bounds(width,height)
 main:drawRect(0,0,width,height,1,0,0,0)
 if texture then main:drawTextureScaled(texture,x,y,w,h,1,1,1,1)end
 -- Keep the native white title and menu readable over the bright flight footage.
 main:drawRect(0,0,width,height,.22,0,0,0)
end

function B.close()
 B.audio(false)
 B.started=nil;B.lastReady=nil;B.frameRequests=nil
 -- The engine owns shared textures; never destroy objects still used by its render queue.
 B.textures={}
end

-- Rendering stops when menus are hidden; audio restoration must not depend on another draw.
function B.guardAudio()
 if not B.audioManager then return end
 local main=MainScreen and MainScreen.instance
 if not main or main.inGame or not main:getIsVisible() or not VSC.Settings.mainMenuBrand()
  or not VSC.Settings.muteMenuBackground() then B.audio(false) end
end
if Events.OnFETick then Events.OnFETick.Add(B.guardAudio) end
if Events.OnPreMapLoad then Events.OnPreMapLoad.Add(B.close) end
if Events.OnCreatePlayer then Events.OnCreatePlayer.Add(B.close) end

-- Recover a lease left by the previous Lua environment before any new menu draw.
local manager=getSoundManager and getSoundManager()
local recovered=lease.read(manager)
if recovered then
 B.audioManager=manager;B.volumes=recovered.volumes;B.optionVolumes=recovered.options;B.uiMuted=recovered.ui;B.legacyVolumeMute=recovered.legacy
 if not recovered.legacy then B.musicStateOwner=manager end
 B.audio(false)
 print('[VSC] menu audio restored after Lua reload')
end
