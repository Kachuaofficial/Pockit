local ROOT = "C:/Users/shiva/Documents/pockit"

local function log(message) print(tostring(message)) end

local function all_clips(folder)
    local out = {}
    for key, value in pairs(folder:GetClipList() or {}) do
        local clip = nil
        if type(value) == "userdata" then clip = value
        elseif type(key) == "userdata" then clip = key end
        if clip then table.insert(out, clip) end
    end
    return out
end

local function clip_name(clip)
    local props = clip:GetClipProperty() or {}
    return string.lower((props["Clip Name"] or props["File Name"] or clip:GetName() or "") .. " " .. (props["File Path"] or ""))
end

local function find_clip(clips, needles)
    for _, clip in pairs(clips) do
        local haystack = clip_name(clip)
        for _, needle in ipairs(needles) do
            if string.find(haystack, needle, 1, true) then return clip end
        end
    end
    return nil
end

local function find_tool(comp, regid)
    for _, tool in pairs(comp:GetToolList(false) or {}) do
        if type(tool) == "userdata" then
            local attrs = tool:GetAttrs() or {}
            if attrs.TOOLS_RegID == regid then return tool end
        end
    end
    return nil
end

local function key_number(comp, tool, name, keys)
    tool[name] = comp:BezierSpline()
    for _, key in ipairs(keys) do tool[name][key[1]] = key[2] end
end

local function key_point(comp, tool, name, keys)
    tool[name] = comp:PolyPath()
    for _, key in ipairs(keys) do tool[name][key[1]] = {key[2], key[3]} end
end

local function add_reference_motion(item, title_a, title_b, kicker, layout)
    local comp = item:AddFusionComp()
    if not comp then error("Fusion composition unavailable") end
    local duration = item:GetDuration() or 90
    local last = math.max(2, duration - 1)
    comp:Lock()
    local ok, err = pcall(function()
        local media_in = find_tool(comp, "MediaIn")
        local media_out = find_tool(comp, "MediaOut")
        if not media_in or not media_out then error("MediaIn/MediaOut missing") end

        local zoom = comp:AddTool("Transform", -8, 0)
        zoom.Input = media_in.Output
        key_number(comp, zoom, "Size", {{0, 1.03}, {last, 1.12}})

        local wash = comp:AddTool("Background", -7, -2)
        wash.TopLeftRed = 0.035; wash.TopLeftGreen = 0.025; wash.TopLeftBlue = 0.03; wash.TopLeftAlpha = 0.48
        local base = comp:AddTool("Merge", -5, 0)
        base.Background = zoom.Output; base.Foreground = wash.Output

        local ring = comp:AddTool("Background", -5, -3)
        ring.TopLeftRed = 0.96; ring.TopLeftGreen = 0.04; ring.TopLeftBlue = 0.16; ring.TopLeftAlpha = 0.82
        local ring_mask = comp:AddTool("EllipseMask", -6, -4)
        ring_mask.Solid = 0; ring_mask.BorderWidth = 0.018
        ring_mask.Center = layout == "top" and {0.80, 0.30} or {0.18, 0.70}
        key_number(comp, ring_mask, "Width", {{0, 0.04}, {10, 0.42}, {last, 0.48}})
        key_number(comp, ring_mask, "Height", {{0, 0.04}, {10, 0.24}, {last, 0.28}})
        ring.EffectMask = ring_mask.Mask
        local ring_merge = comp:AddTool("Merge", -3, 0)
        ring_merge.Background = base.Output; ring_merge.Foreground = ring.Output

        local bar = comp:AddTool("Background", -3, -3)
        bar.TopLeftRed = 0.96; bar.TopLeftGreen = 0.04; bar.TopLeftBlue = 0.16; bar.TopLeftAlpha = 0.96
        local bar_mask = comp:AddTool("RectangleMask", -4, -4)
        bar_mask.Center = layout == "top" and {0.5, 0.80} or {0.5, 0.20}
        bar_mask.Height = 0.008; bar_mask.CornerRadius = 0.5
        key_number(comp, bar_mask, "Width", {{0, 0}, {8, 0.82}, {last, 0.90}})
        bar.EffectMask = bar_mask.Mask
        local bar_merge = comp:AddTool("Merge", -1, 0)
        bar_merge.Background = ring_merge.Output; bar_merge.Foreground = bar.Output

        local y = layout == "top" and 0.76 or 0.25
        local a = comp:AddTool("TextPlus", 0, 1)
        a.StyledText = title_a; a.Font = "Arial"; a.Style = "Bold"; a.Size = 0.060
        a.Red1 = 1; a.Green1 = 0.97; a.Blue1 = 0.93; a.Alpha1 = 1
        key_point(comp, a, "Center", {{0, -0.18, y}, {9, 0.5, y}, {last, 0.5, y}})
        key_number(comp, a, "End", {{0, 0}, {10, 1}, {last, 1}})

        local merge_a = comp:AddTool("Merge", 2, 0)
        merge_a.Background = bar_merge.Output; merge_a.Foreground = a.Output

        local b = comp:AddTool("TextPlus", 1, 2)
        b.StyledText = title_b; b.Font = "Arial"; b.Style = "Bold"; b.Size = 0.056
        b.Red1 = 0.96; b.Green1 = 0.04; b.Blue1 = 0.16; b.Alpha1 = 1
        key_point(comp, b, "Center", {{2, 1.18, y - 0.070}, {13, 0.5, y - 0.070}, {last, 0.5, y - 0.070}})
        key_number(comp, b, "End", {{4, 0}, {15, 1}, {last, 1}})

        local merge_b = comp:AddTool("Merge", 4, 0)
        merge_b.Background = merge_a.Output; merge_b.Foreground = b.Output

        local small = comp:AddTool("TextPlus", 3, 2)
        small.StyledText = kicker; small.Font = "Arial"; small.Style = "Regular"; small.Size = 0.025
        small.Red1 = 1; small.Green1 = 0.82; small.Blue1 = 0.78; small.Alpha1 = 1
        small.Center = {0.5, y - 0.132}
        key_number(comp, small, "End", {{12, 0}, {24, 1}, {last, 1}})

        local final_merge = comp:AddTool("Merge", 6, 0)
        final_merge.Background = merge_b.Output; final_merge.Foreground = small.Output
        key_number(comp, final_merge, "Blend", {{0, 0}, {5, 1}, {math.max(6, last - 5), 1}, {last, 0}})
        media_out.Input = final_merge.Output
    end)
    comp:Unlock()
    if not ok then error(err) end
end

local function add_panda_motion(item)
    local comp = item:AddFusionComp()
    if not comp then error("Panda Fusion composition unavailable") end
    local duration = item:GetDuration() or 52
    local last = math.max(2, duration - 1)
    comp:Lock()
    local ok, err = pcall(function()
        local media_in = find_tool(comp, "MediaIn")
        local media_out = find_tool(comp, "MediaOut")
        local bg = comp:AddTool("Background", -6, 0)
        bg.TopLeftRed = 0.10; bg.TopLeftGreen = 0.008; bg.TopLeftBlue = 0.045; bg.TopLeftAlpha = 1
        local panda = comp:AddTool("Transform", -4, 1); panda.Input = media_in.Output
        key_number(comp, panda, "Size", {{0, 0.78}, {10, 0.96}, {last, 0.88}})
        key_number(comp, panda, "Angle", {{0, -4}, {10, 2}, {last, 0}})
        local merge = comp:AddTool("Merge", -2, 0); merge.Background = bg.Output; merge.Foreground = panda.Output
        local title = comp:AddTool("TextPlus", 0, 2)
        title.StyledText = "MONEY STRESS?"; title.Font = "Arial"; title.Style = "Bold"; title.Size = 0.052
        title.Red1 = 1; title.Green1 = 0.96; title.Blue1 = 0.92; title.Alpha1 = 1; title.Center = {0.5, 0.86}
        key_number(comp, title, "End", {{0, 0}, {12, 1}, {last, 1}})
        local merge2 = comp:AddTool("Merge", 2, 0); merge2.Background = merge.Output; merge2.Foreground = title.Output
        local sub = comp:AddTool("TextPlus", 1, 3)
        sub.StyledText = "PANDA NE LIST HIDE KAR DI."; sub.Font = "Arial"; sub.Style = "Bold"; sub.Size = 0.030
        sub.Red1 = 1; sub.Green1 = 0.28; sub.Blue1 = 0.36; sub.Alpha1 = 1; sub.Center = {0.5, 0.10}
        key_number(comp, sub, "End", {{8, 0}, {22, 1}, {last, 1}})
        local merge3 = comp:AddTool("Merge", 4, 0); merge3.Background = merge2.Output; merge3.Foreground = sub.Output
        media_out.Input = merge3.Output
    end)
    comp:Unlock()
    if not ok then error(err) end
end

local function add_logo_motion(item)
    local comp = item:AddFusionComp()
    if not comp then error("Logo Fusion composition unavailable") end
    local duration = item:GetDuration() or 120
    local last = math.max(2, duration - 1)
    comp:Lock()
    local ok, err = pcall(function()
        local media_in = find_tool(comp, "MediaIn")
        local media_out = find_tool(comp, "MediaOut")
        local bg = comp:AddTool("Background", -8, 0)
        bg.TopLeftRed = 0.965; bg.TopLeftGreen = 0.89; bg.TopLeftBlue = 0.84; bg.TopLeftAlpha = 1
        local circle = comp:AddTool("Background", -7, -2)
        circle.TopLeftRed = 0.96; circle.TopLeftGreen = 0.04; circle.TopLeftBlue = 0.16; circle.TopLeftAlpha = 1
        local circle_mask = comp:AddTool("EllipseMask", -8, -3); circle_mask.Center = {0.5, 0.52}
        key_number(comp, circle_mask, "Width", {{0, 0}, {16, 1.25}, {last, 1.45}})
        key_number(comp, circle_mask, "Height", {{0, 0}, {16, 0.70}, {last, 0.82}})
        circle.EffectMask = circle_mask.Mask
        local circle_merge = comp:AddTool("Merge", -5, 0); circle_merge.Background = bg.Output; circle_merge.Foreground = circle.Output
        local logo = comp:AddTool("Transform", -3, 1); logo.Input = media_in.Output
        key_number(comp, logo, "Size", {{0, 0.35}, {14, 0.92}, {24, 0.82}, {last, 0.86}})
        key_number(comp, logo, "Angle", {{0, -8}, {15, 0}, {last, 0}})
        local logo_merge = comp:AddTool("Merge", -1, 0); logo_merge.Background = circle_merge.Output; logo_merge.Foreground = logo.Output
        local headline = comp:AddTool("TextPlus", 1, 2)
        headline.StyledText = "YOUR MONEY. YOUR POCKIT."; headline.Font = "Arial"; headline.Style = "Bold"; headline.Size = 0.048
        headline.Red1 = 0.08; headline.Green1 = 0.02; headline.Blue1 = 0.04; headline.Alpha1 = 1; headline.Center = {0.5, 0.19}
        key_number(comp, headline, "End", {{12, 0}, {32, 1}, {last, 1}})
        local text_merge = comp:AddTool("Merge", 3, 0); text_merge.Background = logo_merge.Output; text_merge.Foreground = headline.Output
        local cta = comp:AddTool("TextPlus", 2, 3)
        cta.StyledText = "DOWNLOAD POCKIT NOW"; cta.Font = "Arial"; cta.Style = "Bold"; cta.Size = 0.034
        cta.Red1 = 1; cta.Green1 = 0.95; cta.Blue1 = 0.92; cta.Alpha1 = 1; cta.Center = {0.5, 0.11}
        key_number(comp, cta, "Size", {{24, 0.75}, {36, 1.10}, {46, 1}, {last, 1}})
        local cta_merge = comp:AddTool("Merge", 5, 0); cta_merge.Background = text_merge.Output; cta_merge.Foreground = cta.Output
        media_out.Input = cta_merge.Output
    end)
    comp:Unlock()
    if not ok then error(err) end
end

local function run()
    local pm = resolve:GetProjectManager()
    local project = pm:GetCurrentProject()
    if not project then error("No active Resolve project") end
    local media_pool = project:GetMediaPool()
    local root = media_pool:GetRootFolder()

    project:SetSetting("timelineFrameRate", "30")
    project:SetSetting("timelinePlaybackFrameRate", "30")
    project:SetSetting("timelineResolutionWidth", "1080")
    project:SetSetting("timelineResolutionHeight", "1920")

    media_pool:ImportMedia({ROOT .. "/docs/POCKIT_OFFICIAL_LOGO.png"})
    local clips = all_clips(root)
    local lifestyle = find_clip(clips, {"lv_0_", "20261125203818"})
    local screen = find_clip(clips, {"record_", "record_2026"})
    local panda_a = find_clip(clips, {"pose_aa.png"})
    local panda_b = find_clip(clips, {"pose_am.png"})
    local panda_c = find_clip(clips, {"pose_az.png"})
    local panda_d = find_clip(clips, {"pose_bz.png"})
    local logo = find_clip(clips, {"chatgpt image", "pockit_official_logo"})
    if not lifestyle or not screen or not panda_a or not panda_b or not panda_c or not panda_d or not logo then error("One or more source assets are missing") end

    local existing = {}
    for i = 1, project:GetTimelineCount() do
        local timeline = project:GetTimelineByIndex(i)
        if timeline then existing[timeline:GetName()] = true end
    end
    local name = "Pockit_Reference_Style"
    local suffix = 2
    while existing[name] do name = "Pockit_Reference_Style_v" .. suffix; suffix = suffix + 1 end
    local timeline = media_pool:CreateEmptyTimeline(name, "00:00:00:00")
    if not timeline then error("Timeline creation failed") end
    project:SetCurrentTimeline(timeline)
    timeline:SetSetting("useCustomSettings", "1")
    timeline:SetSetting("timelineResolutionWidth", "1080")
    timeline:SetSetting("timelineResolutionHeight", "1920")

    local function append_video(item, source_start, seconds, record_frame)
        local props = item:GetClipProperty() or {}
        local source_fps = props["FPS"] or 30
        local start_frame = math.floor(source_start * source_fps + 0.5)
        local end_frame = start_frame + math.floor(seconds * source_fps + 0.5) - 1
        local result = media_pool:AppendToTimeline({{mediaPoolItem=item, startFrame=start_frame, endFrame=end_frame, mediaType=1, trackIndex=1, recordFrame=record_frame}})
        return result and result[1] or nil
    end

    local sections = {
        append_video(lifestyle, 0, 3, 0),
        append_video(lifestyle, 9, 3, 90),
        append_video(screen, 0, 4, 180),
        append_video(screen, 25, 4, 300),
        append_video(screen, 41, 4, 420),
        append_video(screen, 55, 4, 540)
    }
    local panda_sources = {panda_a, panda_b, panda_c, panda_d}
    for i = 1, 4 do timeline:AddTrack("video") end
    for i = 1, 4 do
        local panda_result = media_pool:AppendToTimeline({{mediaPoolItem=panda_sources[i], startFrame=0, endFrame=29, mediaType=1, trackIndex=i, recordFrame=660 + ((i - 1) * 30)}})
        sections[6 + i] = panda_result and panda_result[1] or nil
    end
    local logo_result = media_pool:AppendToTimeline({{mediaPoolItem=logo, startFrame=0, endFrame=119, mediaType=1, trackIndex=5, recordFrame=780}})
    sections[11] = logo_result and logo_result[1] or nil
    for i = 1, 11 do if not sections[i] then error("Append failed at section " .. i) end end

    local titles = {
        {"SALARY AAYI...", "MOOD UPGRADED.", "The month starts beautifully.", "bottom"},
        {"BUT WAIT...", "PAISA GAYA KAHAN?", "Every rupee deserves an answer.", "top"},
        {"HAR EXPENSE.", "EK JAGAH.", "See the complete picture instantly.", "bottom"},
        {"TRACK.", "BUDGET. SAVE.", "Small habits. Big difference.", "top"},
        {"SMART BUDGETS.", "ZERO CONFUSION.", "Stay ahead before overspending.", "bottom"},
        {"SPLIT BILLS.", "BINA DRAMA.", "Friends stay friends.", "top"}
    }
    for i = 1, 6 do
        local ok, err = pcall(function() add_reference_motion(sections[i], titles[i][1], titles[i][2], titles[i][3], titles[i][4]) end)
        if not ok then log("Motion warning " .. i .. ": " .. tostring(err)) end
    end
    for i = 7, 10 do pcall(function() add_panda_motion(sections[i]) end) end
    pcall(function() add_logo_motion(sections[11]) end)

    timeline:AddMarker(0, "Pink", "HOOK", "Salary aayi / paisa gaya kahan", 180, "pockit_hook")
    timeline:AddMarker(180, "Yellow", "PRODUCT", "Track, budget, save, split", 480, "pockit_product")
    timeline:AddMarker(660, "Cyan", "PANDA", "Panda hides the list", 120, "pockit_panda")
    timeline:AddMarker(780, "Red", "CTA", "Download Pockit Now", 120, "pockit_cta")
    pm:SaveProject()
    resolve:OpenPage("edit")
    log("SUCCESS timeline=" .. name .. " duration=30s sections=11 style=reference-inspired")
end

local ok, err = pcall(run)
if not ok then log("ERROR: " .. tostring(err)); error(err) end
