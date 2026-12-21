(() => {
  'use strict'
  const canvas = document.querySelector('canvas')
  const face = document.createElement('canvas')
  face.width = face.height = 192
  const pen = face.getContext('2d')
  const reduce = matchMedia('(prefers-reduced-motion: reduce)')
  const clock = new Intl.DateTimeFormat(undefined, {hour: '2-digit', minute: '2-digit', hour12: false})
  let renderer, watch, scene, camera, screen, fallback
  let running = true, visible = false, quiet = false, disposed = false
  let scanning = false, linked = false, bpm = null, steps = null, pastel = false
  let frame = 0, timer = 0, last = 0, lastFace = -Infinity
  let spin = 0, target = 0, velocity = 0, pointer = null, start = 0
  const limit = 35 * Math.PI / 180
  const reduced = () => quiet || reduce.matches || !!fallback

  function model(T) {
    renderer = new T.WebGLRenderer({canvas, alpha: true, antialias: true, powerPreference: 'low-power'})
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2))
    renderer.setSize(canvas.clientWidth, canvas.clientHeight, false)
    scene = new T.Scene()
    watch = new T.Group()
    scene.add(watch, new T.HemisphereLight(0xf1f7ff, 0x887569, 1.65))
    camera = new T.OrthographicCamera(-2, 2, 2.4, -2.4, 0.1, 24)
    camera.position.z = 10
    for (const [color, power, x, y, z] of [[0xffecd8, 3.6, -3, 5, 4], [0xb7dbff, 5, 4, 2, -2], [0xffffff, 1.3, 2, -4, 3]]) {
      const light = new T.DirectionalLight(color, power)
      light.position.set(x, y, z)
      scene.add(light)
    }
    function mesh(geometry, material, x, y, z) {
      const part = new T.Mesh(geometry, material)
      part.position.set(x, y, z)
      watch.add(part)
      return part
    }
    function finish(color, metalness, roughness) {
      return new T.MeshStandardMaterial({color, metalness, roughness})
    }
    function rounded(width, height, radius) {
      const x = width / 2, y = height / 2, r = radius
      const s = new T.Shape()
      s.moveTo(-x+r, -y)
      s.lineTo(x-r,-y); s.quadraticCurveTo(x,-y,x,-y+r)
      s.lineTo(x,y-r); s.quadraticCurveTo(x,y,x-r,y)
      s.lineTo(-x+r,y); s.quadraticCurveTo(-x,y,-x,y-r)
      s.lineTo(-x,-y+r); s.quadraticCurveTo(-x,-y,-x+r,-y)
      return s
    }
    function shell(w, h, r, bevel, depth, z, mat) {
      const geo = new T.ExtrudeGeometry(rounded(w,h,r), {depth, bevelSize: bevel,
        bevelThickness: bevel, bevelSegments: 5, curveSegments: 8})
      mesh(geo, mat, 0, 0, z)
    }
    // Continuous silicone loop with a rounded cross section.
    const band = new T.ExtrudeGeometry(rounded(1.14, 0.105, 0.05), {
      extrudePath: new class extends T.Curve {
        getPoint(t, p = new T.Vector3()) {
          const a = 0.48 + t * (2*Math.PI - 0.96)
          return p.set(0, 1.99*Math.sin(a), 1.51*(Math.cos(a)-1))
        }
      }(), steps: 72, curveSegments: 3, bevelEnabled: false
    })
    mesh(band, finish(0x383d46, 0.05, 0.56), 0, 0, 0)
    shell(1.75, 2, 0.43, 0.16, 0.24, -0.31, finish(0x717983, 0.67, 0.27))
    shell(1.71, 1.96, 0.42, 0.12, 0.055, 0.005, finish(0x111622, 0.28, 0.2))
    const crown = mesh(new T.CylinderGeometry(0.177, 0.177, 0.19, 28),
      finish(0x92999f, 0.72, 0.28), 1.07, 0.38, -0.14)
    crown.rotation.z = Math.PI/2
    mesh(new T.CylinderGeometry(0.126, 0.126, 0.012, 24), finish(0x262c36, 0.48, 0.27),
      1.17, 0.38, -0.14).rotation.z = Math.PI/2
    const glass = new T.ShapeGeometry(rounded(1.72,1.97,0.41), 8)
    const {position, uv} = glass.attributes
    for (let i=0; i<uv.count; i++) uv.setXY(i, position.getX(i)/1.72+0.5, position.getY(i)/1.97+0.5)
    screen = new T.CanvasTexture(face)
    screen.colorSpace = T.SRGBColorSpace
    screen.generateMipmaps = false
    screen.minFilter = T.LinearFilter
    mesh(glass, new T.MeshBasicMaterial({map: screen}), 0,0,0.183)
  }

  function paint(t) {
    pen.fillStyle = '#070a11'
    pen.fillRect(0,0,192,192)
    const accent = pastel ? '#6be4ca' : '#ff813d'
    const wave = reduced() ? 0.5 : (t % 1600) / 1600
    pen.textAlign = 'center'
    if (scanning) {
      pen.strokeStyle = accent
      pen.lineWidth = 5
      for (let i=0; i<3; i++) {
        const phase = (wave + i/3) % 1
        pen.globalAlpha = 1-phase
        pen.beginPath(); pen.arc(96,95,10+phase*77,0,Math.PI*2); pen.stroke()
      }
      pen.globalAlpha = 1
    } else {
      const value = bpm ?? steps
      pen.fillStyle = linked ? accent : '#8591a6'
      if (!bpm) { pen.beginPath(); pen.arc(96,41,6,0,Math.PI*2); pen.fill() }
      if (bpm) {
        pen.font = 'bold ' + Math.round(30+5*Math.sin(wave*Math.PI*4)) + 'px sans-serif'
        pen.fillText('♥',96,53)
      }
      pen.fillStyle = value === null ? '#aab5c9' : '#ffffff'
      pen.font = 'bold ' + (value === null ? 51 : 68) + 'px sans-serif'
      pen.fillText(value ?? clock.format(new Date()),96,119,164)
      pen.fillStyle = accent
      pen.font = 'bold 24px sans-serif'
      pen.fillText(bpm ? 'BPM' : steps !== null ? 'STEPS' : linked ? 'READY' : '',96,156)
    }
    const shine = pen.createLinearGradient(0,0,135,192)
    shine.addColorStop(0,'#dbeeff5a')
    shine.addColorStop(0.39,'#cee7ff0d')
    shine.addColorStop(0.4,'#ffffff00')
    shine.addColorStop(1,'#a8cefa18')
    pen.fillStyle = shine
    pen.fillRect(0,0,192,192)
    if (screen) screen.needsUpdate = true
    lastFace = t
  }

  function cleanGL() {
    if (!renderer) return
    watch?.children.forEach(part => { part.geometry.dispose(); part.material.dispose() })
    screen?.dispose()
    scene?.clear()
    renderer.dispose()
    if (!renderer.getContext().isContextLost()) renderer.forceContextLoss()
    renderer = scene = watch = screen = camera = null
  }
  function useFallback() {
    cleanGL()
    fallback = document.createElement('canvas')
    fallback.width = 256
    fallback.height = 312
    canvas.replaceWith(fallback)
    const c = fallback.getContext('2d')
    const body = c.createLinearGradient(32,0,224,0)
    ;['#161a20','#9198a2','#434852','#171c23','#707887'].forEach((col,i) => body.addColorStop(i/4,col))
    function box(x,y,w,h,r,color) {
      c.fillStyle = color
      c.beginPath()
      c.moveTo(x+r,y)
      c.arcTo(x+w,y,x+w,y+h,r)
      c.arcTo(x+w,y+h,x,y+h,r)
      c.arcTo(x,y+h,x,y,r)
      c.arcTo(x,y,x+w,y,r)
      c.fill()
    }
    box(68,8,120,296,48,body)
    box(210,100,16,33,6,body)
    box(40,57,176,198,49,body)
    box(47,64,162,184,44,'#090c12')
    box(53,70,150,172,39,'#080a10')
    c.clip()
    observer.unobserve(canvas)
    observer.observe(fallback)
    refresh()
  }
  function draw(t) {
    frame = 0
    if (!running || !visible || document.hidden || disposed) return
    const dt = Math.min((t-last)/1000, 0.25)
    last = t
    if (reduced()) {
      spin = target
      velocity = 0
    } else {
      // Exact critically damped spring, stable even when the WebView misses frames.
      const decay = Math.exp(-22*dt)
      const offset = spin-target
      const delta = (velocity + 22*offset)*dt
      spin = Math.max(-limit, Math.min(limit, target + (offset+delta)*decay))
      velocity = (velocity-22*delta)*decay
    }
    if (t-lastFace >= (scanning || bpm ? 60 : 1000)) paint(t)
    if (renderer) {
      watch.rotation.set(-0.13,spin-0.28,0.21,'YXZ')
      watch.position.set(-0.23+spin*0.9,0.08,0)
      renderer.render(scene,camera)
    } else {
      fallback.getContext('2d').drawImage(face,53,70,150,172)
      fallback.style.rotate = 'y '+spin+'rad'
    }
    if (document.title !== 'Watch ready' && (fallback || canvas.width)) document.title = 'Watch ready'
    if (Math.abs(target-spin) > 0.0005 || Math.abs(velocity) > 0.01) {
      frame = requestAnimationFrame(draw)
    } else if (!reduced() && (scanning || bpm)) {
      timer = setTimeout(refresh, 66)
    } else if (bpm === null && steps === null && !scanning) {
      timer = setTimeout(refresh, 60000-Date.now()%60000)
    }
  }
  function refresh() {
    cancelAnimationFrame(frame)
    clearTimeout(timer)
    frame = timer = 0
    lastFace = -Infinity
    const active = running && visible && !document.hidden && !disposed
    document.body.classList.toggle('moving', active && !reduced())
    if (active) frame = requestAnimationFrame(draw)
  }
  const observer = new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; refresh() })
  const resize = new ResizeObserver(() => {
    renderer?.setSize(canvas.clientWidth, canvas.clientHeight, false)
    refresh()
  })
  resize.observe(canvas)
  observer.observe(canvas)
  document.addEventListener('visibilitychange',refresh)
  reduce.addEventListener('change',refresh)
  canvas.addEventListener('webglcontextlost', () => { if (!disposed && !fallback) useFallback() })
  window.setWatch = (active, reduceMotion, cool, scan, connected, rate, count) => {
    if (disposed) return
    running = active
    quiet = reduceMotion
    pastel = cool
    scanning = scan
    linked = connected
    bpm = linked && Number.isInteger(rate) && rate > 0 ? rate : null
    steps = linked && Number.isInteger(count) && count >= 0 ? count : null
    refresh()
  }
  window.turnWatch = fraction => {
    target = limit * Math.max(-1,Math.min(1,fraction))
    if (!frame && running && visible && !document.hidden && !disposed) {
      clearTimeout(timer)
      last = performance.now() - 16
      frame = requestAnimationFrame(draw)
    }
  }
  document.onpointerdown = e => { pointer = e.pointerId; start = e.clientX }
  document.onpointermove = e => { if (e.pointerId === pointer) window.turnWatch((e.clientX-start)*2/innerWidth) }
  document.onpointerup = document.onpointercancel = () => { pointer = null; window.turnWatch(0) }
  window.disposeWatch = () => {
    if (disposed) return
    disposed = true
    refresh()
    observer.disconnect()
    resize.disconnect()
    document.removeEventListener('visibilitychange',refresh)
    reduce.removeEventListener('change',refresh)
    cleanGL()
    face.width = face.height = 0
    document.onpointerdown = document.onpointermove = document.onpointerup = document.onpointercancel = null
  }
  window.addEventListener('pagehide',window.disposeWatch,{once:true})
  try { model(THREE) } catch { useFallback() }
})()
