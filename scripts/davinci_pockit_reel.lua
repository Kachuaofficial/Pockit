local LOG_PATH = "C:/Users/shiva/Documents/pockit/davinci_build_log.txt"
local ROOT = "C:/Users/shiva/Documents/pockit"

local function log(msg)
    print(tostring(msg))
end

local function number(value, fallback)
    return tonumber(tostring(value)) or fallback
end

local function all_clips(folder, out)
    out = out or {}
    for key, value in pairs(folder:GetClipList() or {}) do
        local clip = nil
        if type(value) == "userdata" then clip = value
        elseif type(key) == "userdata" then clip = key end
        if clip then table.insert(out, clip) end
    end
    return out
end

local function clip_info(item)
    local p = item:GetClipProperty() or {}
    local name = p["Clip Name"] or p["File Name"] or item:GetName() or ""
    local path = p["File Path"] or ""
    local fps = number(p["FPS"] or p["Frame Rate"] or 30, 30)
    return name, path, fps
end

local function find_clip(clips, needle1, needle2)
    for _, clip in pairs(clips) do
        local name, path = clip_info(clip)
        local hay = string.lower(name .. " " .. path)
        if string.find(hay, needle1, 1, true) or (needle2 and string.find(hay, needle2, 1, true)) then
            return clip
        end
    end
    return nil
end

local function find_tool(comp, regid)
    for _, tool in pairs(comp:GetToolList(false) or {}) do
        if type(tool) == "userdata" then
            local a = tool:GetAttrs() or {}
            if a.TOOLS_RegID == regid then return tool end
        end
    end
    return nil
end

local function anim_number(comp, tool, input_name, keys)
    tool[input_name] = comp:BezierSpline()
    for _, kv in ipairs(keys) do tool[input_name][kv[1]] = kv[2] end
end

local function anim_point(comp, tool, input_name, keys)
    tool[input_name] = comp:PolyPath()
    for _, kv in ipairs(keys) do tool[input_name][kv[1]] = {kv[2], kv[3]} end
end

local function add_motion(item, headline, subline, accent, style)
    local comp = item:AddFusionComp()
    if not comp then error("Fusion comp unavailable: " .. item:GetName()) end
    local duration = math.max(2, number(item:GetDuration(), 60))
    local last = duration - 1
    comp:Lock()
    local ok, err = pcall(function()
        local mi = find_tool(comp, "MediaIn")
        local mo = find_tool(comp, "MediaOut")
        if not mi or not mo then error("MediaIn/MediaOut missing") end

        local plate = comp:AddTool("Transform", -6, 0)
        plate.Input = mi.Output
        anim_number(comp, plate, "Size", {{0, 1.02}, {last, 1.10}})

        local pill = comp:AddTool("Background", -4, -1)
        pill.TopLeftRed = accent[1]; pill.TopLeftGreen = accent[2]; pill.TopLeftBlue = accent[3]
        pill.TopLeftAlpha = 0.92
        local mask = comp:AddTool("RectangleMask", -5, -2)
        mask.Width = 0.86; mask.Height = 0.15; mask.CornerRadius = 0.22
        local y = style == "top" and 0.79 or 0.21
        mask.Center = {0.5, y}
        pill.EffectMask = mask.Mask

        local m1 = comp:AddTool("Merge", -2, 0)
        m1.Background = plate.Output; m1.Foreground = pill.Output
        anim_number(comp, m1, "Blend", {{0, 0}, {6, 1}, {math.max(7, last - 5), 1}, {last, 0}})

        local title = comp:AddTool("TextPlus", 0, 1)
        title.StyledText = headline
        title.Font = "Arial"; title.Style = "Bold"
        title.Size = string.len(headline) < 23 and 0.052 or 0.041
        title.Red1 = 1; title.Green1 = 0.97; title.Blue1 = 0.94; title.Alpha1 = 1
        title.Enabled3 = 1; title.Red3 = 0.03; title.Green3 = 0.01; title.Blue3 = 0.02
        title.Alpha3 = 0.75; title.SoftnessX3 = 5; title.SoftnessY3 = 5
        title.Offset3 = {0.012, -0.012}
        anim_point(comp, title, "Center", {{0, 0.5, y - 0.07}, {8, 0.5, y}, {last, 0.5, y + 0.01}})
        anim_number(comp, title, "End", {{0, 0}, {math.min(12, last), 1}, {last, 1}})

        local m2 = comp:AddTool("Merge", 2, 0)
        m2.Background = m1.Output; m2.Foreground = title.Output
        local final = m2.Output

        if subline and subline ~= "" then
            local sub = comp:AddTool("TextPlus", 1, 2)
            sub.StyledText = subline; sub.Font = "Arial"; sub.Style = "Regular"; sub.Size = 0.024
            sub.Red1 = 1; sub.Green1 = 0.84; sub.Blue1 = 0.82; sub.Alpha1 = 1
            sub.Center = {0.5, y - 0.052}
            anim_number(comp, sub, "End", {{5, 0}, {math.min(18, last), 1}, {last, 1}})
            local m3 = comp:AddTool("Merge", 4, 0)
            m3.Background = m2.Output; m3.Foreground = sub.Output
            final = m3.Output
        end
        mo.Input = final
    end)
    comp:Unlock()
    if not ok then error(err) end
end

local function add_logo_motion(item)
    local comp = item:AddFusionComp()
    if not comp then error("Logo Fusion comp unavailable") end
    local duration = math.max(2, number(item:GetDuration(), 90))
    local last = duration - 1
    comp:Lock()
    local ok, err = pcall(function()
        local mi = find_tool(comp, "MediaIn"); local mo = find_tool(comp, "MediaOut")
        if not mi or not mo then error("Logo MediaIn/MediaOut missing") end
        local bg = comp:AddTool("Background", -6, 0)
        bg.TopLeftRed = 0.16; bg.TopLeftGreen = 0.015; bg.TopLeftBlue = 0.08; bg.TopLeftAlpha = 1
        local logo = comp:AddTool("Transform", -4, 1); logo.Input = mi.Output
        anim_number(comp, logo, "Size", {{0, 0.55}, {12, 0.94}, {24, 0.84}, {last, 0.88}})
        anim_number(comp, logo, "Angle", {{0, -7}, {16, 0}, {last, 0}})
        local glow = comp:AddTool("SoftGlow", -2, 1); glow.Input = logo.Output
        glow.Gain = 1.1; glow.GlowSize = 22
        local m1 = comp:AddTool("Merge", 0, 0); m1.Background = bg.Output; m1.Foreground = glow.Output

        local tag = comp:AddTool("TextPlus", 0, 2)
        tag.StyledText = "YOUR MONEY. YOUR POCKIT."
        tag.Font = "Arial"; tag.Style = "Bold"; tag.Size = 0.044
        tag.Red1 = 1; tag.Green1 = 0.95; tag.Blue1 = 0.93; tag.Alpha1 = 1; tag.Center = {0.5, 0.22}
        anim_number(comp, tag, "End", {{8, 0}, {28, 1}, {last, 1}})
        local cta = comp:AddTool("TextPlus", 1, 2)
        cta.StyledText = "DOWNLOAD POCKIT NOW"
        cta.Font = "Arial"; cta.Style = "Bold"; cta.Size = 0.033
        cta.Red1 = 1; cta.Green1 = 0.72; cta.Blue1 = 0.75; cta.Alpha1 = 1; cta.Center = {0.5, 0.135}
        anim_number(comp, cta, "Size", {{18, 0.82}, {30, 1.08}, {40, 1}, {last, 1}})
        local m2 = comp:AddTool("Merge", 2, 0); m2.Background = m1.Output; m2.Foreground = tag.Output
        local m3 = comp:AddTool("Merge", 4, 0); m3.Background = m2.Output; m3.Foreground = cta.Output
        mo.Input = m3.Output
    end)
    comp:Unlock()
    if not ok then error(err) end
end

local function run()
    log("Starting Pockit reel build (Lua)")
    local pm = resolve:GetProjectManager(); local project = pm:GetCurrentProject()
    if not project then error("No current project") end
    local mp = project:GetMediaPool(); local root = mp:GetRootFolder()
    project:SetSetting("timelineFrameRate", "30")
    project:SetSetting("timelinePlaybackFrameRate", "30")
    project:SetSetting("timelineResolutionWidth", "1080")
    project:SetSetting("timelineResolutionHeight", "1920")

    local clips = all_clips(root)
    local lifestyle = find_clip(clips, "lv_0_", "20261125203818")
    local screen = find_clip(clips, "record_", "record_2026")
    if not lifestyle or not screen then error("Lifestyle or screen recording missing") end

    local import_options = {ROOT .. "/docs/POCKIT_OFFICIAL_LOGO.png"}
    local frame_names = {}
    for i = 1, 52 do
        local a = string.char(97 + math.floor((i - 1) / 26))
        local b = string.char(97 + ((i - 1) % 26))
        local name = "pose_" .. a .. b .. ".png"
        frame_names[i] = name
        table.insert(import_options, ROOT .. "/panda_individual_frames/" .. name)
    end
    mp:ImportMedia(import_options)
    clips = all_clips(root)
    local logo = find_clip(clips, "chatgpt image", "pockit_official_logo")
    local panda_frames = {}
    for i = 1, 52 do panda_frames[i] = find_clip(clips, string.lower(frame_names[i]), nil) end
    if not logo then error("Logo asset missing") end
    for i = 1, 52 do if not panda_frames[i] then error("Panda frame missing: " .. frame_names[i]) end end

    for i = 1, project:GetTimelineCount() do
        local t = project:GetTimelineByIndex(i)
        if t and t:GetName() == "Pockit_Reel_v1" then mp:DeleteTimelines({t}); break end
    end
    local timeline = mp:CreateEmptyTimeline("Pockit_Reel_v1", "00:00:00:00")
    if not timeline then error("Timeline creation failed") end
    project:SetCurrentTimeline(timeline)
    timeline:SetSetting("useCustomSettings", "1")
    timeline:SetSetting("timelineResolutionWidth", "1080")
    timeline:SetSetting("timelineResolutionHeight", "1920")

    local function append(item, start_sec, duration_sec, record)
        local _, _, fps = clip_info(item)
        local s = math.floor(start_sec * fps + 0.5)
        local e = s + math.max(1, math.floor(duration_sec * fps + 0.5)) - 1
        local r = mp:AppendToTimeline({{mediaPoolItem=item, startFrame=s, endFrame=e, mediaType=1, trackIndex=1, recordFrame=record}})
        return r and r[1] or nil
    end

    local items = {
        append(lifestyle, 0, 2, 0),
        append(lifestyle, 9, 2, 60),
        append(screen, 0, 3, 120),
        append(screen, 25, 3, 210),
        append(screen, 41, 3, 300)
    }
    for i = 1, 52 do
        local rec = 390 + math.floor((i - 1) * 2.5 + 0.5)
        local nxt = 390 + math.floor(i * 2.5 + 0.5)
        local frame_result = mp:AppendToTimeline({{mediaPoolItem=panda_frames[i], startFrame=0, endFrame=math.max(0, nxt-rec-1), mediaType=1, trackIndex=1, recordFrame=rec}})
        if not frame_result or not frame_result[1] then error("Panda append failed at frame " .. i) end
        local frame_item = frame_result[1]
        local desired = math.max(1, nxt - rec)
        local actual = number(frame_item:GetDuration(), desired)
        if actual > desired then frame_item:SetRightOffset(actual - desired) end
        pcall(function() frame_item:SetClipColor("Teal") end)
    end
    local lr = mp:AppendToTimeline({{mediaPoolItem=logo, startFrame=0, endFrame=89, mediaType=1, trackIndex=1, recordFrame=520}})
    items[6] = lr and lr[1] or nil
    if items[6] then
        local logo_duration = number(items[6]:GetDuration(), 90)
        if logo_duration > 90 then items[6]:SetRightOffset(logo_duration - 90) end
    end
    for i = 1, 6 do if not items[i] then error("Append failed at section " .. i) end end

    local colors = {"Orange", "Yellow", "Pink", "Rose", "Purple", "Red"}
    for i, item in ipairs(items) do pcall(function() item:SetClipColor(colors[i]) end) end
    local overlays = {
        {"PAISE AAYE...", "Salary credited. Mood upgraded.", {0.96,0.04,0.16}, "bottom"},
        {"PAR GAYE KAHAN?", "Every rupee deserves an answer.", {0.18,0.02,0.08}, "top"},
        {"HAR EXPENSE. EK JAGAH.", "Your daily money, beautifully organised.", {0.96,0.04,0.16}, "bottom"},
        {"TRACK  -  BUDGET  -  SAVE", "Smarter habits start with clarity.", {0.18,0.02,0.08}, "top"},
        {"DOSTON KA HISAAB, BINA DRAMA.", "Split, remember and settle with ease.", {0.96,0.04,0.16}, "bottom"},
        {"NO MORE MONEY STRESS", "Panda-approved planning.", {0.18,0.02,0.08}, "top"}
    }
    for i = 1, 5 do
        local ok, err = pcall(function() add_motion(items[i], overlays[i][1], overlays[i][2], overlays[i][3], overlays[i][4]) end)
        if not ok then log("Motion section " .. i .. " warning: " .. tostring(err)) end
    end
    local ok_logo, err_logo = pcall(function() add_logo_motion(items[6]) end)
    if not ok_logo then log("Logo motion warning: " .. tostring(err_logo)) end

    timeline:AddMarker(0, "Pink", "HOOK", "Paise aaye...", 60, "pockit_hook")
    timeline:AddMarker(120, "Yellow", "PRODUCT", "App UI feature sequence", 270, "pockit_product")
    timeline:AddMarker(390, "Cyan", "MASCOT", "Panda hides the list", 120, "pockit_mascot")
    timeline:AddMarker(520, "Red", "CTA", "Download Pockit Now", 90, "pockit_cta")
    pm:SaveProject()
    resolve:OpenPage("edit")
    log("SUCCESS timeline=Pockit_Reel_v1 sections=7 pandaFrames=52 target=1080x1920")
end

local ok, err = pcall(run)
if not ok then log("ERROR: " .. tostring(err)); error(err) end
