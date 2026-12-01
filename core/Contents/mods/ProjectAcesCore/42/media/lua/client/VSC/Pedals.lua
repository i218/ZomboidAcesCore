require "VSC/Math"
VSC.Pedals={}
local P,M=VSC.Pedals,VSC.Math
local controls
local bindings={}
local capture
local actions={"yaw","left","right"}

local function parse(value)
    local guid,axis,rest,sign=tostring(value or ""):match("^([%x]+):(%d+):([%d%.%-]+):([%+%-])$")
    rest,axis=tonumber(rest),tonumber(axis)
    if not guid or #guid~=32 or not axis or axis<1 or axis>32
        or not M.finite(rest) or rest< -1 or rest>1 then return nil end
    return {guid=guid:lower(),axis=axis,rest=rest,sign=sign=="+" and 1 or -1}
end

local function value(axes,binding,signed)
    local device=binding and axes[binding.guid]
    local raw=device and device[binding.axis]
    if not M.finite(raw) then return nil end
    local delta=(M.clamp(raw,-1,1)-binding.rest)*binding.sign
    local range=delta<0 and 1+binding.rest*binding.sign or 1-binding.rest*binding.sign
    if range<.05 then return 0 end
    local normalized=M.clamp(delta/range,signed and -1 or 0,1)
    local dead= signed and .035 or .025
    local magnitude=math.max(0,math.abs(normalized)-dead)/(1-dead)
    return normalized<0 and -magnitude or magnitude
end

function P.refresh()
    if not controls then return end
    for _,action in ipairs(actions) do
        bindings[action]=parse(controls:getOption("pedals_"..action):getValue())
    end
end

function P.merge(input)
    if not VSCReadFlightPedalAxes or not (bindings.yaw or bindings.left or bindings.right) then return input end
    local gamepad=VSC.Gamepad
    if gamepad and gamepad.context then
        local _,_,_,data=gamepad.context()
        if data and data.focus then return input end
    end
    local axes=VSCReadFlightPedalAxes()
    if not axes then return input end
    local yaw=value(axes,bindings.yaw,true)
    if yaw~=nil then input.yaw=VSC.Settings.orient("yaw",yaw) end
    input.toeBrakeLeft=value(axes,bindings.left,false)
    input.toeBrakeRight=value(axes,bindings.right,false)
    if yaw~=nil or input.toeBrakeLeft~=nil or input.toeBrakeRight~=nil then input.pedals=true end
    return input
end

local function finishCapture()
    if not capture then return end
    local button=controls:getOption("pedals_capture_"..capture.action).element
    if button then button:setTitle(getText("UI_VSC_PedalsCapture_"..capture.action)) end
    capture=nil
end

local function captureAxis(_,button,action)
    if not VSCReadFlightPedalAxes then return end
    finishCapture()
    capture={action=action,deadline=getTimestampMs()+10000}
    if button then button:setTitle(getText("UI_VSC_PedalsWaiting")) end
end

local function tick()
    if not capture then return end
    local panel=MainOptions and MainOptions.instance
    if not panel or not panel:getIsVisible() or getTimestampMs()>capture.deadline then finishCapture();return end
    local sample=VSCReadFlightPedalAxes()
    if not sample then return end
    if not capture.baseline then capture.baseline=sample;return end
    local best,fallback=0,0
    local guid,axis,rest,sign
    for id,device in pairs(sample) do
        local initial=capture.baseline[id]
        if initial then
            for index,raw in ipairs(device) do
                local start=initial[index]
                if M.finite(raw) and M.finite(start) then
                    local delta=raw-start
                    local amount=math.abs(delta)
                    if amount>best then
                        fallback=best
                        best,guid,axis,rest,sign=amount,id,index,start,delta>0 and "+" or "-"
                    elseif amount>fallback then fallback=amount end
                end
            end
        end
    end
    if not guid or best<.25 or best-fallback<.08 then return end
    local option=controls:getOption("pedals_"..capture.action)
    local binding=string.format("%s:%d:%.5f:%s",guid,axis,rest,sign)
    if option.element then option.element:setText(binding) else option:setValue(binding) end
    finishCapture()
end

function P.addOptions(options)
    controls=options
    options:addTitle("UI_VSC_PedalsTitle")
    options:addDescription("UI_VSC_PedalsInstructions")
    for _,action in ipairs(actions) do
        options:addTextEntry("pedals_"..action,"UI_VSC_Pedals_"..action,"","UI_VSC_PedalsBindingTooltip")
        options:addButton("pedals_capture_"..action,"UI_VSC_PedalsCapture_"..action,nil,captureAxis,P,action)
    end
    if Events.OnFETick then Events.OnFETick.Add(tick) end
    if Events.OnTickEvenPaused then Events.OnTickEvenPaused.Add(tick) end
    Events.OnTick.Add(tick)
end
