require "VSC/IsometricPose"
require "VSC/IsometricOcclusion"
VSC.IsometricOutline={}
local C,M,O,P=VSC.IsometricOutline,VSC.Math,VSC.IsometricOcclusion,VSC.IsometricPose
-- Source-mesh silhouette edges, not a hand-drawn replacement of the aircraft.
-- The bounded ray walk tests REAL positions; the UI projects its lowered image.
function C.draw(assembly,body,terrain,contours,project,emit)
    if not terrain.complete or #terrain.boxes==0 then return 0 end
    local count=0
    for _,component in ipairs(assembly.components) do
        local edges=component.contour and contours[component.contour]
        if edges then
            local offset,_,scale,q=P.component(component,assembly,body)
            local localRay=M.rotate(M.conjugate(q),O.direction)
            localRay=M.v(localRay.x/scale.x,localRay.y/scale.y,localRay.z/scale.z)
            local function point(at)
                local s=component.modelScale
                local p=M.v(edges[at]*scale.x*s,edges[at+1]*scale.y*s,edges[at+2]*scale.z*s)
                return M.add(body.position,M.add(offset,M.rotate(q,p)))
            end
            for at=1,#edges,12 do
                local a=edges[at+6]*localRay.x+edges[at+7]*localRay.y+edges[at+8]*localRay.z
                local b=edges[at+9]*localRay.x+edges[at+10]*localRay.y+edges[at+11]*localRay.z
                if a*b<=0 then
                    local p0,p1=point(at),point(at+3)
                    local x0,y0=project(p0);local x1,y1=project(p1)
                    local steps=math.min(16,math.max(1,math.ceil(math.sqrt((x1-x0)^2+(y1-y0)^2)/6)))
                    for i=0,steps-1 do
                        local t=(i+.5)/steps
                        local state=O.classify(M.add(p0,M.scale(M.sub(p1,p0),t)),terrain)
                        if state=="occluded" or state=="intersection" then
                            emit(x0+(x1-x0)*i/steps,y0+(y1-y0)*i/steps,
                                x0+(x1-x0)*(i+1)/steps,y0+(y1-y0)*(i+1)/steps,state)
                            count=count+1
                            if count>=2048 then return count end
                        end
                    end
                end
            end
        end
    end
    return count
end
return C
