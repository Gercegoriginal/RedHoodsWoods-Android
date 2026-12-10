# Black Souls Android Port Patch (by Gerceg)

module BsPort
  ACH_FILE = File.join(File.dirname(__FILE__), "bs_achievements.json")
  WIDE_FILE = File.join(File.dirname(__FILE__), "bs_wide.txt")
  FPS_FILE  = File.join(File.dirname(__FILE__), "bs_fps.txt")
  @fps_frames = 0
  @fps_last = Time.now
  BS_EN1 = [
    "A","B","C","D","E","a","b","c","d","e",
    "F","G","H","I","J","f","g","h","i","j",
    "K","L","M","N","O","k","l","m","n","o",
    "P","Q","R","S","T","p","q","r","s","t",
    "U","V","W","X","Y","u","v","w","x","y",
    "Z","[","]","^","_","z","{","}","|","~",
    "0","1","2","3","4","!","#","$","%","&",
    "5","6","7","8","9","(",")","*","+","-",
    "/","=","@","<",">",":"," "," ","RU","OK"
  ]
  BS_EN2 = [
    "А","Б","В","Г","Д","а","б","в","г","д",
    "Е","Ё","Ж","З","И","е","ё","ж","з","и",
    "Й","К","Л","М","Н","й","к","л","м","н",
    "О","П","Р","С","Т","о","п","р","с","т",
    "У","Ф","Х","Ц","Ч","у","ф","х","ц","ч",
    "Ш","Щ","Ъ","Ы","Ь","ш","щ","ъ","ы","ь",
    "Э","Ю","Я",".",",","э","ю","я","!","?",
    "0","1","2","3","4","5","6","7","8","9",
    "-","_","(",")","'",":"," "," ","EN","OK"
  ]
  @last_wide = nil
  @hooked = false
  @tick = 0
  @unlocked = {}
  @maps_visited = {}
  @was_in_battle = false

  def self.input_window_class; @input_window_class; end

  def self.valid_ach?(id)
    BOSS_RULES.key?(id) || END_RULES.key?(id)
  end

  def self.load_state
    @unlocked = {}
    return unless File.exist?(ACH_FILE)
    data = File.read(ACH_FILE)
    dirty = false
    data.scan(/"([A-Za-z0-9_]+)"\s*:\s*true/) do |m|
      if valid_ach?(m[0])
        @unlocked[m[0]] = true
      else
        dirty = true
      end
    end
    save_state if dirty
  rescue StandardError
  end

  def self.save_state
    lines = @unlocked.keys.sort.map { |k| "  \"#{k}\": true" }
    File.write(ACH_FILE, "{\n#{lines.join(",\n")}\n}\n")
  rescue StandardError
  end

  def self.unlock(id)
    return unless valid_ach?(id)
    # Если файл удалили кнопкой "Сбросить" в меню — синхронизируемся
    @unlocked.clear unless File.exist?(ACH_FILE)
    return if @unlocked[id]
    @unlocked[id] = true
    save_state
  end

  def self.install_hooks
    return if @hooked
    @hooked = true
    load_state

    # Полная замена кастомного окна ввода (убираем Hiragana/Katakana и HS/FS)
    if defined?(Scene_Name) && defined?(Window_Selectable) && defined?(Window_NameEdit)
      @input_window_class = Class.new(Window_Selectable) do
        def initialize(edit_window)
          x = edit_window.x
          y = edit_window.y + edit_window.height + 8
          w = edit_window.width
          h = fitting_height(9)
          super(x, y, w, h)
          @edit_window = edit_window
          @page = 0
          @index = 0
          refresh
          update_cursor
          activate
        end

        def item_max
          90
        end

        def table
          [BsPort::BS_EN1, BsPort::BS_EN2]
        end

        def character
          @index < 88 ? table[@page][@index] : ""
        end

        def is_page_change?
          @index == 88
        end

        def is_ok?
          @index == 89
        end

        def item_rect(index)
          col = index % 10
          row = index / 10
          gap = 12
          cw = (contents.width - gap) / 10
          x = col * cw + (col >= 5 ? gap : 0)
          Rect.new(x, row * line_height, cw, line_height)
        end

        def refresh
          contents.clear
          change_color(normal_color)
          90.times { |i| draw_text(item_rect(i), table[@page][i], 1) }
        end

        def update_cursor
          cursor_rect.set(item_rect(@index))
        end

        def cursor_movable?
          active
        end

        def cursor_down(wrap)
          @index = (@index + 10) % 90 if @index < 80 || wrap
        end

        def cursor_up(wrap)
          @index = (@index + 80) % 90 if @index >= 10 || wrap
        end

        def cursor_right(wrap)
          if @index % 10 < 9
            @index += 1
          elsif wrap
            @index -= 9
          end
        end

        def cursor_left(wrap)
          if @index % 10 > 0
            @index -= 1
          elsif wrap
            @index += 9
          end
        end

        def cursor_pagedown
          @page = (@page + 1) % table.size
          refresh
        end

        def cursor_pageup
          @page = (@page + table.size - 1) % table.size
          refresh
        end

        def process_cursor_move
          last_page = @page
          super
          update_cursor
          Sound.play_cursor if @page != last_page
        end

        def process_handling
          return unless open? && active
          process_jump if Input.trigger?(:A)
          process_back if Input.repeat?(:B)
          process_ok if Input.trigger?(:C)
        end

        def process_jump
          if @index != 89
            @index = 89
            Sound.play_cursor
          end
        end

        def process_back
          Sound.play_cancel if @edit_window.back
        end

        def process_ok
          if !character.empty?
            if @edit_window.add(character)
              Sound.play_ok
            else
              Sound.play_buzzer
            end
          elsif is_page_change?
            Sound.play_ok
            cursor_pagedown
          elsif is_ok?
            if @edit_window.name.empty?
              if @edit_window.restore_default
                Sound.play_ok
              else
                Sound.play_buzzer
              end
            else
              Sound.play_ok
              call_ok_handler
            end
          end
        end
      end

      Scene_Name.class_eval do
        def start
          super
          @actor = $game_actors[@actor_id]
          @edit_window = Window_NameEdit.new(@actor, @max_char)
          @input_window = BsPort.input_window_class.new(@edit_window)
          @input_window.set_handler(:ok, method(:on_input_ok))
        end

        def update
          super
        end

        def on_input_ok
          @actor.name = @edit_window.name
          return_scene
        end
      end
    end
  rescue StandardError
  end

  BOSS_RULES = {
    "HIRYUHERU"     => ["hellkaiser", "хелкайзер", "виверн", "wyvern", "飛竜"],
    "HADAKA"        => ["naked king", "голый король", "обнажённ", "裸の王"],
    "BUMEREN"       => ["bremen", "бремен", "ブレーメン"],
    "HIENA"         => ["hyena", "гиен", "ハイエナ"],
    "HAMERUN"       => ["hamelin", "гамельн", "крысолов", "ハーメルン"],
    "YROIKISHI"     => ["armor knight", "рыцарь в доспех", "бронированн", "鎧騎士"],
    "PATORASH"      => ["patrasche", "патраш", "パトラッシュ"],
    "HENZERU"       => ["hansel", "гензель", "гретель", "gretel", "ヘンゼル"],
    "KURAKEN"       => ["kraken", "кракен", "クラーケン"],
    "AHIRU"         => ["ugly duckling", "гадкий утён", "утенок", "アヒル"],
    "BEHIMOS"       => ["behemoth", "бегемот", "ベヒーモス"],
    "MAMENOKI"      => ["beanstalk", "бобов", "豆の木"],
    "KANSHISHA"     => ["watcher", "наблюдател", "страж", "監視者"],
    "PETERNPAN"     => ["peter pan", "питер пэн", "ピーターパン"],
    "UTAUHONE"      => ["singing bone", "поющая кость", "歌う骨"],
    "FURYU"         => ["ancient dragon", "древний дракон", "古竜"],
    "KAERU"         => ["frog", "лягуш", "カエル"],
    "ARAJIN"        => ["aladdin", "аладдин", "アラジン"],
    "ADAMU"         => ["adam", "адам", "アダム"],
    "SHINDERERA"    => ["cinderella", "золушк", "シンデレラ"],
    "TAIYOUNOKISHI" => ["sun knight", "рыцарь солнц", "солнечн", "太陽の騎士"],
    "MAKINOBASHA"   => ["carriage", "карет", "馬車"],
    "NINGYO"        => ["mermaid", "русал", "人魚"],
    "SHIKIJOU"      => ["lust", "похот", "色情"],
    "SHIRAYUKI"     => ["snow white", "белоснеж", "白雪"],
    "RAPUN"         => ["rapunzel", "рапунцел", "ラプンツェル"],
    "DEMON"         => ["demon", "демон", "デーモン"],
    "HANCE"         => ["hance", "ганс", "ハンス"],
    "TOKEIWANI"     => ["crocodile", "крокодил", "時計ワニ"],
    "ROBANOOU"      => ["donkey", "ослин", "осёл", "ロバの王"],
    "HELKAISER"     => ["helkaiser", "хелкайзер", "ヘルカイザー"],
    "SHINDOBATO"    => ["sinbad", "синдбад", "シンドバッド"],
    "KOKURYU"       => ["black dragon", "чёрный дракон", "черный дракон", "黒竜"],
    "RIRITH"        => ["lilith", "лилит", "リリス"],
    "BANDA"         => ["bandersnatch", "брандашмыг", "バンダースナッチ"],
    "SHIRASU"       => ["shirasu", "сирас", "シラス"],
    "VIRUTO"        => ["wilt", "вилт", "вильто", "ヴィルト"],
    "VAMPARE"       => ["vampire", "вампир", "ヴァンパイア"],
    "KUROKISHI"     => ["black knight", "чёрный рыцарь", "черный рыцарь", "黒騎士"],
    "BAFO"          => ["baphomet", "бафомет", "バフォメット"],
    "VICTORIA"      => ["victoria", "виктория", "ヴィクトリア"],
    "GOUMONJOOU"    => ["torture queen", "королева пыток", "拷問女王"],
    "AKAZUKIN"      => ["red hood", "красная шапочк", "赤ずきん"],
    "JABA"          => ["jabberwock", "бармаглот", "ジャバウォック"],
    "NOROWASHIANI"  => ["cursed brother", "проклятый брат", "呪わしい兄"],
    "NOROWASHIIMO"  => ["cursed sister", "проклятая сестр", "呪わしい妹"],
    "GOOSE"         => ["goose", "гусын", "матушка гус", "グース"],
    "MATCHIURI"     => ["match girl", "со спичками", "マッチ売"],
    "SEIJUJANNU"    => ["jeanne", "жанна", "ジャンヌ"],
    "SEIJOKATARINA" => ["katarina", "катарина", "каталина", "カタリナ"]
  }

  END_RULES = {
    "A_END"           => ["end a", "ending a", "концовка a", "a_end"],
    "B_END"           => ["end b", "ending b", "концовка b", "b_end"],
    "C_END"           => ["end c", "ending c", "концовка c", "c_end"],
    "D_END"           => ["end d", "ending d", "концовка d", "d_end"],
    "REDHOOD_END"     => ["redhood_end", "красная шапочка", "red hood end"],
    "LEAF_END"        => ["leaf_end", "лиф", "leaf end"],
    "DOROSH_END"      => ["dorosh_end", "дороти", "dorothy end"],
    "JANU_END"        => ["janu_end", "жанна", "jeanne end"],
    "VIKUTORIA_END"   => ["vikutoria_end", "виктория", "victoria end"],
    "MIRANDA_END"     => ["miranda_end", "миранда", "miranda end"],
    "KATARINA_END"    => ["katarina_end", "катарина", "katarina end"],
    "GESU_END"        => ["gesu_end", "гесу", "gesu end"],
    "ERUMA_END"       => ["eruma_end", "эльма", "elma end"],
    "ERIZABEDO_END"   => ["erizabedo_end", "елизавета", "elizabeth end"],
    "ITENDEDTHESTORY" => ["endedthestory", "itendedthestory", "история окончена"]
  }

  def self.match_and_unlock(text, rules)
    return if !text || text.empty?
    low = text.downcase
    rules.each do |ach_id, keys|
      next if @unlocked[ach_id]
      if keys.any? { |k| low.include?(k) }
        unlock(ach_id)
      end
    end
  end

  def self.check_progress
    return unless defined?(SceneManager) && SceneManager.scene
    in_map = defined?(Scene_Map) && SceneManager.scene_is?(Scene_Map)
    in_battle = defined?(Scene_Battle) && SceneManager.scene_is?(Scene_Battle)

    if in_battle && defined?($game_troop) && $game_troop
      @last_enemies = ($game_troop.members.map { |m| m.original_name.to_s } rescue [])
      @was_in_battle = true
    elsif @was_in_battle && in_map
      @was_in_battle = false
      if @last_enemies
        @last_enemies.each { |en_name| match_and_unlock(en_name, BOSS_RULES) }
      end
    end

    # Проверка имён активных переключателей на концовки
    if defined?($game_switches) && $game_switches && defined?($data_system) && $data_system && $data_system.switches
      sw_names = $data_system.switches
      (1...sw_names.size).each do |i|
        next unless $game_switches[i]
        nm = sw_names[i]
        next if !nm || nm.empty?
        match_and_unlock(nm, END_RULES)
      end
    end
  rescue StandardError
  end

  def self.update_fps
    @fps_frames += 1
    now = Time.now
    dt = now - @fps_last
    if dt >= 1.0
      fps = (@fps_frames / dt).round
      File.write(FPS_FILE, fps.to_s) rescue nil
      @fps_frames = 0
      @fps_last = now
    end
  rescue StandardError
  end

  def self.apply_aspect
    return unless File.exist?(WIDE_FILE)
    wide = (File.read(WIDE_FILE).strip == "1")
    return if wide == @last_wide
    @last_wide = wide
    Graphics.fixed_aspect_ratio = !wide if Graphics.respond_to?(:fixed_aspect_ratio=)
  rescue StandardError
  end

  def self.tick
    update_fps
    install_hooks if !@hooked && defined?(Window_NameInput)
    @tick += 1
    apply_aspect if (@tick % 30) == 1
    # check_progress disabled for Red Hood's Woods
  rescue StandardError
  end
end

class << Graphics
  alias_method :__bs_port_update, :update unless method_defined?(:__bs_port_update)
  def update
    BsPort.tick
    __bs_port_update
  end
end

# Фикс квадратиков (□) — замена всех неподдерживаемых шрифтом символов на базовый ASCII
module BsPort
  UNKNOWN_LOG = File.join(File.dirname(__FILE__), "bs_unknown_chars.txt")
  @logged_chars = {}

  def self.clean_text(s)
    return s unless s.is_a?(String)
    return s if s.ascii_only?
    out = s.dup
    out.gsub!(/[【〔［]/, "[")
    out.gsub!(/[】〕］]/, "]")
    out.gsub!(/[《≪〈]/, "<")
    out.gsub!(/[》≫〉]/, ">")
    out.gsub!(/[「『«]/, '"')
    out.gsub!(/[」』»]/, '"')
    out.gsub!(/[×✕✖╳]/, "x")
    out.gsub!(/[個本枚冊回体]/, "")
    out.gsub!(/[　 ]/, " ")
    out.gsub!(/[・•·]/, "-")
    out.gsub!(/[～〜]/, "~")
    out.gsub!(/[：]/, ":")
    out.gsub!(/[！]/, "!")
    out.gsub!(/[？]/, "?")
    out.gsub!(/[（]/, "(")
    out.gsub!(/[）]/, ")")
    out.gsub!(/[＋]/, "+")
    out.gsub!(/[－—―–]/, "-")
    out.gsub!(/[…]/, "...")
    out.gsub!(/[№]/, "#")
    out.gsub!(/[♪♥♡★☆◆◇■□●○▲▼※]/, "*")
    out.gsub!(/[→⇒]/, "->")
    out.gsub!(/[←⇐]/, "<-")
    # Логируем и убираем любые оставшиеся иероглифы/спецсимволы (не ASCII и не кириллица)
    out.gsub!(/[^\x00-\x7F\u0400-\u04FF]/) do |ch|
      code = ch.ord
      unless @logged_chars[code]
        @logged_chars[code] = true
        File.open(UNKNOWN_LOG, "a") { |f| f.puts(format("U+%04X %s", code, ch)) } rescue nil
      end
      ""
    end
    out
  end
end

class Bitmap
  alias_method :__bs_draw_text, :draw_text unless method_defined?(:__bs_draw_text)
  alias_method :__bs_text_size, :text_size unless method_defined?(:__bs_text_size)

  def draw_text(*args)
    idx = args[0].is_a?(Rect) ? 1 : 4
    args[idx] = BsPort.clean_text(args[idx]) if args[idx].is_a?(String)
    __bs_draw_text(*args)
  end

  def text_size(str)
    __bs_text_size(BsPort.clean_text(str))
  end
end


# Author Touch Mode Engine (1st tap = select, 2nd tap = confirm; tap outside menus = skip / interact)
module BsPort
  TOUCH_MODE_FILE = File.join(File.dirname(__FILE__), "bs_touch_mode.txt")
  TAP_FILE        = File.join(File.dirname(__FILE__), "bs_tap.txt")
  @author_touch = false
  @touch_hooks_installed = false
  @tap_pending = false
  @tap_x = 0
  @tap_y = 0
  @last_tap_seq = nil
  @selectable_seen_frame = -100
  @touch_mode_tick = 0

  def self.refresh_touch_mode
    @touch_mode_tick += 1
    return if @touch_mode_tick > 1 && (@touch_mode_tick % 20) != 0
    @author_touch = File.exist?(TOUCH_MODE_FILE) && File.read(TOUCH_MODE_FILE).strip == "2"
  rescue StandardError
  end

  def self.author_touch?
    @author_touch
  end

  def self.map_screen_to_game(tx, ty, sw, sh)
    gw = Graphics.width.to_f
    gh = Graphics.height.to_f
    fixed = Graphics.respond_to?(:fixed_aspect_ratio) ? Graphics.fixed_aspect_ratio : true
    if !fixed
      sc_h = sh.to_f
      sc_w = [sh.to_f * 1.60, sw.to_f].min
      ox = (sw.to_f - sc_w) / 2.0
      oy = 0.0
    else
      res_r = gw / gh
      win_r = sw.to_f / sh.to_f
      if res_r > win_r
        sc_w = sw.to_f
        sc_h = sc_w / res_r
      else
        sc_h = sh.to_f
        sc_w = sc_h * res_r
      end
      ox = (sw.to_f - sc_w) / 2.0
      oy = (sh.to_f - sc_h) / 2.0
    end
    gx = ((tx - ox) * gw / sc_w).to_i
    gy = ((ty - oy) * gh / sc_h).to_i
    [gx, gy]
  end

  def self.on_input_update
    refresh_touch_mode
    @tap_pending = false
    install_touch_hooks unless @touch_hooks_installed
    return unless @author_touch
    return unless File.exist?(TAP_FILE)
    parts = File.read(TAP_FILE).strip.split
    return if parts.size < 5
    seq = parts[0]
    return if seq == @last_tap_seq
    @last_tap_seq = seq
    tx = parts[1].to_f
    ty = parts[2].to_f
    sw = parts[3].to_f
    sh = parts[4].to_f
    return if sw <= 0 || sh <= 0
    @tap_x, @tap_y = map_screen_to_game(tx, ty, sw, sh)
    @tap_pending = true
  rescue StandardError
  end

  def self.consume_tap!
    @tap_pending = false
  end

  def self.tap_pending?
    @author_touch && @tap_pending
  end

  def self.menu_active?
    return true if (Graphics.frame_count - @selectable_seen_frame) <= 1
    return true if defined?(Scene_File) && defined?(SceneManager) && SceneManager.scene.is_a?(Scene_File)
    false
  rescue StandardError
    false
  end

  def self.synth_ok?
    @author_touch && @tap_pending && !menu_active?
  end

  def self.mark_selectable_active
    @selectable_seen_frame = Graphics.frame_count
  rescue StandardError
  end

  def self.handle_selectable_tap(win)
    return unless @author_touch
    return unless win.active && win.visible && !win.disposed? && win.open?
    mark_selectable_active
    return unless @tap_pending

    mx = @tap_x
    my = @tap_y
    wx = win.x
    wy = win.y
    if win.viewport
      wx += win.viewport.rect.x - win.viewport.ox
      wy += win.viewport.rect.y - win.viewport.oy
    end
    return unless mx >= wx && mx < wx + win.width && my >= wy && my < wy + win.height

    pad = win.respond_to?(:standard_padding) ? win.standard_padding : 12
    # Прокрутка длинных списков по верхнему/нижнему краю окна
    if win.respond_to?(:top_row) && win.respond_to?(:page_row_max) && win.respond_to?(:row_max) && win.row_max > win.page_row_max
      if my < wy + pad
        win.top_row = [win.top_row - 1, 0].max
        Sound.play_cursor
        consume_tap!
        return
      elsif my >= wy + win.height - pad
        win.top_row = [win.top_row + 1, win.row_max - win.page_row_max].min
        Sound.play_cursor
        consume_tap!
        return
      end
    end

    return unless mx >= wx + pad && mx < wx + win.width - pad && my >= wy + pad && my < wy + win.height - pad

    cx = mx - (wx + pad) + win.ox
    cy = my - (wy + pad) + win.oy
    cnt = win.respond_to?(:item_max) ? win.item_max : 0
    return if cnt <= 0

    hit = nil
    cnt.times do |i|
      r = win.item_rect(i)
      next unless r
      if cx >= r.x && cx < r.x + r.width && cy >= r.y && cy < r.y + r.height
        hit = i
        break
      end
    end
    return unless hit

    consume_tap!
    if win.index == hit
      can_ok = win.respond_to?(:process_ok) && (!win.respond_to?(:ok_enabled?) || win.ok_enabled? || (BsPort.input_window_class && win.is_a?(BsPort.input_window_class)))
      win.process_ok if can_ok
    else
      if win.respond_to?(:select)
        win.select(hit)
      else
        win.index = hit if win.respond_to?(:index=)
      end
      Sound.play_cursor
    end
  rescue StandardError
  end

  def self.handle_savefile_tap(scene)
    return unless tap_pending?
    wins = scene.instance_variable_get(:@savefile_windows)
    return unless wins && !wins.empty?
    mx = @tap_x
    my = @tap_y
    wins.each_with_index do |w, i|
      next unless w && w.visible && !w.disposed?
      wx = w.x + (w.viewport ? w.viewport.rect.x - w.viewport.ox : 0)
      wy = w.y + (w.viewport ? w.viewport.rect.y - w.viewport.oy : 0)
      next unless mx >= wx && mx < wx + w.width && my >= wy && my < wy + w.height

      consume_tap!
      cur = scene.instance_variable_get(:@index).to_i
      if cur == i
        scene.send(:on_savefile_ok) if scene.respond_to?(:on_savefile_ok, true)
      else
        wins[cur].selected = false if wins[cur]
        scene.instance_variable_set(:@index, i)
        w.selected = true
        scene.send(:ensure_cursor_visible) if scene.respond_to?(:ensure_cursor_visible, true)
        Sound.play_cursor
      end
      break
    end
  rescue StandardError
  end

  def self.install_touch_hooks
    return if @touch_hooks_installed
    return unless defined?(Window_Selectable)
    @touch_hooks_installed = true

    Window_Selectable.class_eval do
      alias_method :__bs_sel_update, :update unless method_defined?(:__bs_sel_update)
      alias_method :__bs_sel_activate, :activate unless method_defined?(:__bs_sel_activate)

      def activate
        BsPort.mark_selectable_active
        __bs_sel_activate
      end

      def update
        __bs_sel_update
        BsPort.handle_selectable_tap(self)
      end
    end

    if defined?(Scene_File)
      Scene_File.class_eval do
        alias_method :__bs_file_update, :update unless method_defined?(:__bs_file_update)
        def update
          __bs_file_update
          BsPort.handle_savefile_tap(self)
        end
      end
    end
  rescue StandardError
  end
end

class << Input
  alias_method :__bs_input_update, :update unless method_defined?(:__bs_input_update)
  alias_method :__bs_input_trigger, :trigger? unless method_defined?(:__bs_input_trigger)

  def update
    __bs_input_update
    BsPort.on_input_update
  end

  def trigger?(sym)
    return true if __bs_input_trigger(sym)
    return true if sym == :C && BsPort.synth_ok?
    false
  end
end
