import os
import traceback


LOG_PATH = r"C:\Users\shiva\Documents\pockit\davinci_build_log.txt"
PROJECT_ROOT = r"C:\Users\shiva\Documents\pockit"


def log(message):
    with open(LOG_PATH, "a", encoding="utf-8") as handle:
        handle.write(str(message) + "\n")


def get_resolve():
    try:
        return bmd.scriptapp("Resolve")
    except Exception:
        try:
            import DaVinciResolveScript as dvr
            return dvr.scriptapp("Resolve")
        except Exception:
            return None


def all_clips(folder):
    result = []
    clips = folder.GetClipList() or []
    result.extend(clips)
    for sub in folder.GetSubFolderList() or []:
        result.extend(all_clips(sub))
    return result


def clip_info(item):
    props = item.GetClipProperty() or {}
    name = props.get("Clip Name") or props.get("File Name") or item.GetName()
    path = props.get("File Path", "")
    try:
        fps = float(props.get("FPS") or props.get("Frame Rate") or 30)
    except Exception:
        fps = 30.0
    return name, path, fps, props


def find_clip(clips, predicate):
    for clip in clips:
        name, path, fps, props = clip_info(clip)
        if predicate(name.lower(), path.lower(), props):
            return clip
    return None


def source_range(item, start_seconds, duration_seconds):
    _, _, fps, _ = clip_info(item)
    start = int(round(start_seconds * fps))
    end = start + max(1, int(round(duration_seconds * fps))) - 1
    return start, end


def tool_by_regid(comp, regid):
    for tool in (comp.GetToolList(False) or {}).values():
        attrs = tool.GetAttrs() or {}
        if attrs.get("TOOLS_RegID") == regid:
            return tool
    return None


def animate_number(comp, tool, input_name, keys):
    spline = comp.BezierSpline()
    setattr(tool, input_name, spline)
    inp = getattr(tool, input_name)
    for frame, value in keys:
        inp[int(frame)] = value


def animate_point(comp, tool, input_name, keys):
    path = comp.PolyPath()
    setattr(tool, input_name, path)
    inp = getattr(tool, input_name)
    for frame, value in keys:
        inp[int(frame)] = list(value)


def add_motion_graphics(item, headline, subline, accent, style="bottom"):
    comp = item.AddFusionComp()
    if not comp:
        log("Fusion comp failed for " + item.GetName())
        return False
    duration = max(2, int(item.GetDuration()))
    end = duration - 1
    comp.Lock()
    try:
        media_in = tool_by_regid(comp, "MediaIn")
        media_out = tool_by_regid(comp, "MediaOut")
        if not media_in or not media_out:
            log("Missing MediaIn/MediaOut for " + item.GetName())
            return False

        # Constant, subtle push-in adds energy even to static-looking footage.
        plate = comp.AddTool("Transform", -5, 0)
        plate.Input = media_in.Output
        animate_number(comp, plate, "Size", [(0, 1.02), (end, 1.105)])

        # Soft coral pill behind the kinetic headline.
        pill = comp.AddTool("Background", -3, -1)
        pill.TopLeftRed = accent[0]
        pill.TopLeftGreen = accent[1]
        pill.TopLeftBlue = accent[2]
        pill.TopLeftAlpha = 0.90
        mask = comp.AddTool("RectangleMask", -4, -2)
        mask.Width = 0.84
        mask.Height = 0.145 if subline else 0.105
        mask.CornerRadius = 0.22
        mask.Center = [0.5, 0.205 if style == "bottom" else 0.78]
        pill.EffectMask = mask.Mask

        merge_pill = comp.AddTool("Merge", -1, 0)
        merge_pill.Background = plate.Output
        merge_pill.Foreground = pill.Output
        animate_number(comp, merge_pill, "Blend", [(0, 0.0), (5, 1.0), (max(6, end - 5), 1.0), (end, 0.0)])

        title = comp.AddTool("TextPlus", -2, 2)
        title.StyledText = headline
        title.Font = "Arial"
        title.Style = "Bold"
        title.Size = 0.054 if len(headline) < 22 else 0.043
        title.Red1 = 1.0
        title.Green1 = 0.97
        title.Blue1 = 0.94
        title.Alpha1 = 1.0
        title.Enabled3 = 1
        title.Red3 = 0.05
        title.Green3 = 0.01
        title.Blue3 = 0.04
        title.Alpha3 = 0.7
        title.SoftnessX3 = 5.0
        title.SoftnessY3 = 5.0
        title.Offset3 = [0.012, -0.012]
        y = 0.225 if style == "bottom" else 0.80
        animate_point(comp, title, "Center", [(0, (0.5, y - 0.07)), (8, (0.5, y)), (end, (0.5, y + 0.01))])
        animate_number(comp, title, "End", [(0, 0.0), (10, 1.0), (end, 1.0)])

        merge_title = comp.AddTool("Merge", 1, 0)
        merge_title.Background = merge_pill.Output
        merge_title.Foreground = title.Output

        final_output = merge_title.Output
        if subline:
            subtitle = comp.AddTool("TextPlus", 0, 2)
            subtitle.StyledText = subline
            subtitle.Font = "Arial"
            subtitle.Style = "Regular"
            subtitle.Size = 0.025
            subtitle.Red1 = 1.0
            subtitle.Green1 = 0.84
            subtitle.Blue1 = 0.82
            subtitle.Alpha1 = 1.0
            subtitle.Center = [0.5, y - 0.052]
            animate_number(comp, subtitle, "End", [(5, 0.0), (17, 1.0), (end, 1.0)])
            merge_sub = comp.AddTool("Merge", 3, 0)
            merge_sub.Background = merge_title.Output
            merge_sub.Foreground = subtitle.Output
            final_output = merge_sub.Output

        media_out.Input = final_output
        comp.SetAttrs({"COMPS_Name": "Pockit_Motion_Graphics"})
        return True
    finally:
        comp.Unlock()


def add_logo_motion(item):
    comp = item.AddFusionComp()
    if not comp:
        return False
    duration = max(2, int(item.GetDuration()))
    end = duration - 1
    comp.Lock()
    try:
        media_in = tool_by_regid(comp, "MediaIn")
        media_out = tool_by_regid(comp, "MediaOut")
        if not media_in or not media_out:
            return False

        # Branded gradient background.
        bg = comp.AddTool("Background", -6, 0)
        bg.Type = "Vertical"
        bg.TopLeftRed, bg.TopLeftGreen, bg.TopLeftBlue, bg.TopLeftAlpha = 0.16, 0.015, 0.08, 1.0
        bg.TopRightRed, bg.TopRightGreen, bg.TopRightBlue, bg.TopRightAlpha = 0.95, 0.04, 0.18, 1.0

        logo = comp.AddTool("Transform", -4, 1)
        logo.Input = media_in.Output
        animate_number(comp, logo, "Size", [(0, 0.56), (12, 0.93), (22, 0.84), (end, 0.88)])
        animate_number(comp, logo, "Angle", [(0, -7.0), (16, 0.0), (end, 0.0)])

        glow = comp.AddTool("SoftGlow", -2, 1)
        glow.Input = logo.Output
        glow.Gain = 1.1
        glow.GlowSize = 22.0

        merge_logo = comp.AddTool("Merge", 0, 0)
        merge_logo.Background = bg.Output
        merge_logo.Foreground = glow.Output

        tagline = comp.AddTool("TextPlus", 0, 2)
        tagline.StyledText = "YOUR MONEY. YOUR POCKIT."
        tagline.Font = "Arial"
        tagline.Style = "Bold"
        tagline.Size = 0.044
        tagline.Red1, tagline.Green1, tagline.Blue1, tagline.Alpha1 = 1.0, 0.95, 0.93, 1.0
        tagline.Center = [0.5, 0.22]
        animate_number(comp, tagline, "End", [(8, 0.0), (28, 1.0), (end, 1.0)])

        cta = comp.AddTool("TextPlus", 1, 2)
        cta.StyledText = "DOWNLOAD POCKIT NOW  ↓"
        cta.Font = "Arial"
        cta.Style = "Bold"
        cta.Size = 0.033
        cta.Red1, cta.Green1, cta.Blue1, cta.Alpha1 = 1.0, 0.72, 0.75, 1.0
        cta.Center = [0.5, 0.135]
        animate_number(comp, cta, "LayoutSize", [(18, 0.82), (30, 1.08), (38, 1.0), (end, 1.0)])

        merge_tag = comp.AddTool("Merge", 2, 0)
        merge_tag.Background = merge_logo.Output
        merge_tag.Foreground = tagline.Output
        merge_cta = comp.AddTool("Merge", 4, 0)
        merge_cta.Background = merge_tag.Output
        merge_cta.Foreground = cta.Output
        media_out.Input = merge_cta.Output
        comp.SetAttrs({"COMPS_Name": "Pockit_Logo_Reveal"})
        return True
    finally:
        comp.Unlock()


def main():
    if os.path.exists(LOG_PATH):
        os.remove(LOG_PATH)
    log("Starting Pockit reel build")
    resolve = get_resolve()
    if not resolve:
        raise RuntimeError("Resolve scripting connection unavailable")
    pm = resolve.GetProjectManager()
    project = pm.GetCurrentProject()
    if not project:
        raise RuntimeError("No current Resolve project")
    media_pool = project.GetMediaPool()
    root = media_pool.GetRootFolder()

    project.SetSettings({
        "timelineFrameRate": "30",
        "timelinePlaybackFrameRate": "30",
        "timelineResolutionWidth": "1080",
        "timelineResolutionHeight": "1920",
        "videoMonitorFormat": "HD 1080p 30",
    })

    clips = all_clips(root)
    lifestyle = find_clip(clips, lambda n, p, _: n.startswith("lv_0_") or "20261125203818" in n)
    screen = find_clip(clips, lambda n, p, _: n.startswith("record_") or "record_2026" in n)
    if not lifestyle or not screen:
        raise RuntimeError("Required lifestyle or screen recording clip not found")

    logo_path = os.path.join(PROJECT_ROOT, "docs", "POCKIT_OFFICIAL_LOGO.png")
    seq_first = os.path.join(PROJECT_ROOT, "panda_resolve_sequence", "panda_anim_0001.png")
    imported = media_pool.ImportMedia([
        {"FilePath": logo_path},
        {"FilePath": seq_first, "StartIndex": 1, "EndIndex": 52},
    ]) or []
    clips = all_clips(root)
    logo = find_clip(clips, lambda n, p, _: "pockit_official_logo" in p or "pockit_official_logo" in n)
    panda = find_clip(clips, lambda n, p, _: "panda_anim_" in n or "panda_resolve_sequence" in p)
    if not logo:
        logo = find_clip(clips, lambda n, p, _: "chatgpt image" in n)
    if not panda:
        panda_path = os.path.join(PROJECT_ROOT, "panda_preview.png")
        media_pool.ImportMedia([{"FilePath": panda_path}])
        clips = all_clips(root)
        panda = find_clip(clips, lambda n, p, _: "panda_preview" in n or "panda_preview" in p)
    if not logo or not panda:
        raise RuntimeError("Logo or panda asset not available")
    try:
        panda.SetClipProperty("Video Frame Rate", "12")
    except Exception:
        pass

    # Rebuild only our named timeline, leaving any user timeline untouched.
    for index in range(1, project.GetTimelineCount() + 1):
        existing = project.GetTimelineByIndex(index)
        if existing and existing.GetName() == "Pockit_Reel_v1":
            media_pool.DeleteTimelines([existing])
            break
    timeline = media_pool.CreateEmptyTimeline("Pockit_Reel_v1", "00:00:00:00")
    if not timeline:
        raise RuntimeError("Could not create timeline")
    project.SetCurrentTimeline(timeline)
    timeline.SetSettings({
        "useCustomSettings": "1",
        "timelineFrameRate": "30",
        "timelinePlaybackFrameRate": "30",
        "timelineResolutionWidth": "1080",
        "timelineResolutionHeight": "1920",
    })

    layout = []
    def add_video(item, source_start_sec, source_duration_sec, record_frame):
        start, end = source_range(item, source_start_sec, source_duration_sec)
        result = media_pool.AppendToTimeline([{
            "mediaPoolItem": item,
            "startFrame": start,
            "endFrame": end,
            "mediaType": 1,
            "trackIndex": 1,
            "recordFrame": record_frame,
        }])
        return result[0] if result else None

    layout.append(add_video(lifestyle, 0.0, 2.0, 0))
    layout.append(add_video(lifestyle, 9.0, 2.0, 60))
    layout.append(add_video(screen, 0.0, 3.0, 120))
    layout.append(add_video(screen, 25.0, 3.0, 210))
    layout.append(add_video(screen, 41.0, 3.0, 300))

    panda_result = media_pool.AppendToTimeline([{
        "mediaPoolItem": panda,
        "startFrame": 0,
        "endFrame": 47,
        "mediaType": 1,
        "trackIndex": 1,
        "recordFrame": 390,
    }])
    layout.append(panda_result[0] if panda_result else None)
    logo_result = media_pool.AppendToTimeline([{
        "mediaPoolItem": logo,
        "startFrame": 0,
        "endFrame": 89,
        "mediaType": 1,
        "trackIndex": 1,
        "recordFrame": 510,
    }])
    layout.append(logo_result[0] if logo_result else None)
    if any(item is None for item in layout):
        raise RuntimeError("One or more reel sections could not be appended")

    # Consistent vertical fill and clip organization.
    for index, item in enumerate(layout):
        item.SetProperties({
            "TransformEnabled": True,
            "ZoomX": 1.0,
            "ZoomY": 1.0,
            "ZoomGang": True,
            "RetimeAndScalingEnabled": True,
            "Scaling": 1,
        })
        item.SetClipColor(["Orange", "Yellow", "Pink", "Rose", "Purple", "Teal", "Red"][index])

    overlays = [
        ("PAISE AAYE...", "Salary credited. Mood upgraded.", (0.96, 0.04, 0.16), "bottom"),
        ("PAR GAYE KAHAN?", "Every rupee deserves an answer.", (0.18, 0.02, 0.08), "top"),
        ("HAR EXPENSE. EK JAGAH.", "Your daily money, beautifully organised.", (0.96, 0.04, 0.16), "bottom"),
        ("TRACK  •  BUDGET  •  SAVE", "Smarter habits start with clarity.", (0.18, 0.02, 0.08), "top"),
        ("DOSTON KA HISAAB, BINA DRAMA.", "Split, remember and settle with ease.", (0.96, 0.04, 0.16), "bottom"),
        ("NO MORE MONEY STRESS", "Panda-approved planning.", (0.18, 0.02, 0.08), "top"),
    ]
    for item, overlay in zip(layout[:6], overlays):
        add_motion_graphics(item, *overlay)
    add_logo_motion(layout[6])

    timeline.AddMarker(0, "Pink", "HOOK", "Paise aaye...", 60, "pockit_hook")
    timeline.AddMarker(120, "Yellow", "PRODUCT", "App UI feature sequence", 270, "pockit_product")
    timeline.AddMarker(390, "Cyan", "MASCOT", "Panda payoff", 120, "pockit_mascot")
    timeline.AddMarker(510, "Red", "CTA", "Download Pockit Now", 90, "pockit_cta")
    project.SetCurrentTimeline(timeline)
pm.SaveProject()
    resolve.OpenPage("edit")
    log("SUCCESS timeline=Pockit_Reel_v1 sections=7 duration_frames=600")


try:
    main()
except Exception:
    log("ERROR")
    log(traceback.format_exc())
    raise
