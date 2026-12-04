local function newList()
    local list, keys = {}, {}
    local watch = { MAX_TYPES = 50 }

    local function validName(name)
        return type(name) == "string" and name ~= "" and #name <= 200
            and string.find(name, ";", 1, true) == nil
    end

    local function add(name)
        if keys[name] then return true end
        if #list >= watch.MAX_TYPES then return false end
        list[#list + 1] = name
        keys[name] = true
        return true
    end

    function watch.clear()
        list, keys = {}, {}
    end

    function watch.load(encoded)
        watch.clear()
        if type(encoded) ~= "string" then return end
        local start = 1
        while start <= #encoded do
            local stop = string.find(encoded, ";", start, true) or #encoded + 1
            local name = string.gsub(string.sub(encoded, start, stop - 1), "^%s+", "")
            name = string.gsub(name, "%s+$", "")
            if validName(name) and not add(name) then break end
            start = stop + 1
        end
    end

    function watch.encode() return table.concat(list, ";") end
    function watch.contains(name) return keys[name] == true end
    function watch.count() return #list end
    function watch.at(index) return list[index] end
    function watch.isFull() return #list >= watch.MAX_TYPES end

    function watch.removeAt(index)
        local name = list[index]
        if name == nil then return false end
        table.remove(list, index)
        keys[name] = nil
        return true
    end

    function watch.toggle(name)
        if not validName(name) then return "bad" end
        if watch.contains(name) then
            for i = 1, #list do
                if list[i] == name then watch.removeAt(i); break end
            end
            return "removed"
        end
        if not add(name) then return "full" end
        return "added"
    end

    function watch.targets()
        local targets = {}
        for i = 1, #list do targets[list[i]] = true end
        return targets
    end

    return watch
end

EtherWatchlist = newList()
EtherWatchlist.new = newList
