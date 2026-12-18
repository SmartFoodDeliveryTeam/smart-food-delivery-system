package presentation.gui;

import application.usecase.*;
import domain.model.*;
import domain.model.MenuItem;
import domain.policy.*;
import infrastructure.notification.*;
import infrastructure.payment.CashPaymentService;
import infrastructure.persistence.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import java.util.function.Function;
import javax.imageio.ImageIO;

/** Optional desktop presentation adapter; all domain operations use the existing application services. */
public final class SmartFoodGui {
    private static final Color GREEN = new Color(23, 91, 67), DARK = new Color(22, 46, 38),
            LIGHT = new Color(242, 246, 243), TEXT = new Color(28, 47, 41), MUTED = new Color(92, 115, 103),
            BORDER = new Color(221, 229, 223), WHITE = Color.WHITE, SOFT = new Color(225, 239, 230);
    private static final BigDecimal DELIVERY_RATE = new BigDecimal("2.00");
    static final class Services {
        final AuthService auth;
        final CatalogService catalog;
        final FileOrderRepository storage;
        final OrderService orders;
        final CheckoutService checkout;
        final DriverAssignmentService assignments;
        Services(Path data, boolean preview) {
            var users = new FileUserRepository(data.resolve("users.txt"));
            var restaurants = new FileRestaurantRepository(data.resolve("restaurants.txt"), data.resolve("menu-items.txt"));
            storage = new FileOrderRepository(data.resolve("orders.txt"));
            auth = new AuthService(users);
            catalog = new CatalogService(restaurants);
            Map<String, String> settings = preview ? Map.of("NOTIFICATION_MODE", "console")
                    : NotificationFactory.loadSettings(Path.of("."), System.getenv());
            var events = new OrderEventPublisher(List.of(new CustomerNotificationObserver(
                    NotificationFactory.create(users, settings)), new OperationsNotificationObserver()));
            orders = new OrderService(restaurants, storage, FileDeliveryPolicy.load(data.resolve("delivery-policy.txt")), events, Clock.systemUTC());
            checkout = new CheckoutService(storage, DeliveryPricingStrategy.perKm(DELIVERY_RATE), new CashPaymentService());
            assignments = new DriverAssignmentService(new FileDriverRepository(data.resolve("drivers.txt"), storage), storage, events);
        }
        List<Order> visibleOrders(User user) {
            return storage.findAll().stream().filter(o -> user.getRole() == Role.MANAGER
                    || o.getCustomerUsername().equals(user.getUsername())).toList();
        }
    }

    private final Services services;
    private final JPanel root = new JPanel(new BorderLayout());
    private User user;
    private JPanel body, nav;
    private JLabel message;
    private String screen;
    private String selectedOrder;
    private final Map<String, Integer> cart = new LinkedHashMap<>();
    private String restaurantId;
    private List<MenuItem> menu = List.of();

    SmartFoodGui(Services services) {
        this.services = services;
        root.setBackground(LIGHT);
        showLogin();
    }

    public static void main(String[] args) throws Exception {
        setupStyle();
        Path data = args.length > 0 ? Path.of(args[0]) : Path.of("data");
        if (args.length > 1 && args[1].equals("--preview")) {
            SwingUtilities.invokeAndWait(() -> {
                try { preview(data, Path.of(args[2])); }
                catch (Exception e) { throw new IllegalStateException(e); }
            });
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try {
                SmartFoodGui app = new SmartFoodGui(new Services(data, false));
                JFrame frame = new JFrame("Smart Food Delivery Management System");
                frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
                frame.setContentPane(app.root);
                frame.setMinimumSize(new Dimension(1040, 700));
                frame.setSize(1280, 820);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Unable to open project data", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private static void setupStyle() throws Exception {
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        Font font = new Font("SansSerif", Font.PLAIN, 14);
        for (Object key : Collections.list(UIManager.getDefaults().keys()))
            if (UIManager.get(key) instanceof javax.swing.plaf.FontUIResource)
                UIManager.put(key, new javax.swing.plaf.FontUIResource(font));
        UIManager.put("Table.focusCellHighlightBorder", BorderFactory.createEmptyBorder());
        UIManager.put("ToolTip.background", WHITE);
    }

    private static JPanel panel(LayoutManager layout, Color bg) { JPanel p = new JPanel(layout); p.setBackground(bg); return p; }
    private static JPanel column(Color bg) { JPanel p = panel(null,bg); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); return p; }
    private static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text); l.setFont(new Font("SansSerif",bold ? Font.BOLD : Font.PLAIN,size)); l.setForeground(color); return l;
    }
    private static JLabel heading(String text) { return label(text, 24, true, TEXT); }
    private static JLabel subtle(String text) { return label(text, 13, false, MUTED); }
    private static JPanel card(LayoutManager layout) {
        JPanel p = panel(layout, WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),new EmptyBorder(18,18,18,18)));
        return p;
    }
    private static JButton button(String label, boolean primary, Runnable run) {
        JButton b = new JButton(label);
        b.setFont(new Font("SansSerif", Font.BOLD, 13));
        b.setMargin(new Insets(10,15,10,15));
        b.setBackground(primary ? GREEN : SOFT); b.setForeground(primary ? WHITE : GREEN);
        b.setFocusPainted(false); b.setBorderPainted(false); b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); b.addActionListener(e -> run.run()); return b;
    }
    private static void add(JPanel p, JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT); p.add(c);
    }
    private static void gap(JPanel p,int h) { p.add(Box.createVerticalStrut(h)); }
    private static void field(JPanel p, String name, JComponent c) {
        JLabel l=label(name,13,true,TEXT);l.setLabelFor(c);add(p,l); gap(p,5);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));
        c.setPreferredSize(new Dimension(220,32)); add(p,c); gap(p,7);
    }
    private static JTextField input(String text) {
        JTextField f = new JTextField(text);
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER), new EmptyBorder(7,9,7,9)));
        f.setBackground(WHITE); return f;
    }
    private static <T> JComboBox<T> combo(T[] values) {
        JComboBox<T> c = new JComboBox<>(values); c.setBackground(WHITE); return c;
    }
    private static JPanel row(Component... cs) {
        JPanel p = panel(new FlowLayout(FlowLayout.LEFT,8,6),WHITE); for(Component c:cs)p.add(c); return p;
    }
    private static String money(BigDecimal v) { return v.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" NIS"; }
    private static String clean(Object v) { return v == null ? "Not assigned" : v.toString().replace('_',' '); }
    private static JTable table(String... cols) {
        JTable t = new JTable(new DefaultTableModel(cols,0){ @Override public boolean isCellEditable(int r,int c){return false;} });
        t.setFont(new Font("SansSerif",Font.PLAIN,14)); t.setRowHeight(39);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); t.setSelectionBackground(SOFT); t.setSelectionForeground(TEXT);
        t.setShowVerticalLines(false); t.setGridColor(BORDER); t.setFillsViewportHeight(true);
        t.getTableHeader().setFont(new Font("SansSerif",Font.BOLD,13)); t.getTableHeader().setBackground(LIGHT);
        t.getTableHeader().setForeground(MUTED); t.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setBorder(new EmptyBorder(0,8,0,8)); t.setDefaultRenderer(Object.class,r);
        return t;
    }
    private static JScrollPane scroll(JComponent c) {
        JScrollPane s = new JScrollPane(c); s.setBorder(BorderFactory.createLineBorder(BORDER));
        s.getViewport().setBackground(WHITE);
        if(c instanceof JTable t) { s.setColumnHeaderView(t.getTableHeader()); t.getTableHeader().setPreferredSize(new Dimension(0,30)); }
        return s;
    }
    private static DefaultTableModel model(JTable t){return (DefaultTableModel)t.getModel();}
    private static void fill(JTable t, List<Object[]> rows) {model(t).setRowCount(0); for(Object[] r:rows)model(t).addRow(r);}
    private static void require(boolean ok,String msg){if(!ok)throw new IllegalArgumentException(msg);}
    private static BigDecimal decimal(String value,String name) {
        try { return new BigDecimal(value.trim()); } catch(NumberFormatException e){throw new IllegalArgumentException("Enter a valid "+name);}
    }

    private void showLogin() {
        user = null; selectedOrder = null; cart.clear(); restaurantId = null;
        root.removeAll(); root.setBackground(LIGHT);
        JPanel page = panel(new GridLayout(1,2), LIGHT);
        JPanel brand = panel(new GridBagLayout(),DARK);
        JPanel intro = column(DARK); intro.setBorder(new EmptyBorder(50,50,50,50));
        add(intro,label("SMART FOOD",18,true,new Color(151,211,171))); gap(intro,35);
        add(intro,label("Smart Food",44,true,WHITE)); gap(intro,4);
        add(intro,label("Delivery System",38,true,WHITE)); gap(intro,24);
        add(intro,label("Browse menus, place your order",17,false,new Color(209,228,217)));
        add(intro,label("and follow every delivery.",17,false,new Color(209,228,217))); gap(intro,36);
        add(intro,label("Customer  /  Manager",14,true,new Color(151,211,171)));
        brand.add(intro); page.add(brand);
        JPanel right=panel(new GridBagLayout(),LIGHT);
        JPanel f=column(WHITE); f.setBorder(new EmptyBorder(42,42,42,42)); f.setPreferredSize(new Dimension(410,415));
        add(f,heading("Sign in")); gap(f,8); add(f,subtle("Use your existing project account.")); gap(f,24);
        JTextField name=input(""); name.setName("login.username"); JPasswordField pass=new JPasswordField(); pass.setName("login.password");
        pass.setBorder(name.getBorder());
        field(f,"Username",name); field(f,"Password",pass);
        JLabel err=label(" ",13,false,new Color(172,60,45));
        Runnable login=()->{
            char[] chars=pass.getPassword();
            try {
                user=services.auth.login(name.getText().trim(),new String(chars));
                pass.setText(""); open(user.getRole()==Role.MANAGER?"Manage orders":"Browse menu");
            } catch(RuntimeException e){err.setText(e.getMessage());}
            finally {Arrays.fill(chars,'\0');}
        };
        JButton sign=button("Sign in",true,login); sign.setMaximumSize(new Dimension(Integer.MAX_VALUE,42)); add(f,sign); gap(f,12); add(f,err);
        pass.addActionListener(e->login.run()); right.add(f); page.add(right);
        root.add(page); root.revalidate(); root.repaint();
    }

    private void open(String name) {
        screen=name; root.removeAll(); root.setBackground(LIGHT);
        nav=column(DARK); nav.setPreferredSize(new Dimension(220,0)); nav.setBorder(new EmptyBorder(28,20,22,20));
        add(nav,label("SMART FOOD",19,true,WHITE)); gap(nav,6);
        add(nav,label("Delivery system",13,false,new Color(160,198,176))); gap(nav,40);
        String[] pages=user.getRole()==Role.MANAGER?new String[]{"Manage orders","Drivers"}:new String[]{"Browse menu","My orders"};
        for(String p:pages){
            JButton b=button(p,p.equals(screen),()->safe(()->open(p)));
            b.setHorizontalAlignment(SwingConstants.LEFT); b.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));
            if(!p.equals(screen)){b.setBackground(DARK);b.setForeground(new Color(203,226,211));}
            add(nav,b); gap(nav,8);
        }
        nav.add(Box.createVerticalGlue());
        add(nav,label(user.getUsername(),16,true,WHITE)); gap(nav,3);
        add(nav,label(user.getRole()==Role.MANAGER?"Manager":"Customer",13,false,new Color(160,198,176))); gap(nav,18);
        JButton out=button("Sign out",false,this::showLogin); out.setMaximumSize(new Dimension(Integer.MAX_VALUE,40));add(nav,out);
        root.add(nav,BorderLayout.WEST);
        JPanel content=panel(new BorderLayout(0,14),LIGHT);content.setBorder(new EmptyBorder(24,26,22,26));
        JPanel top=panel(new BorderLayout(),LIGHT);top.add(heading(name),BorderLayout.WEST);
        JButton refresh=button("Refresh",false,()->safe(()->open(screen)));top.add(refresh,BorderLayout.EAST);
        content.add(top,BorderLayout.NORTH);
        body=panel(new BorderLayout(16,16),LIGHT);content.add(body,BorderLayout.CENTER);
        message=subtle(" ");content.add(message,BorderLayout.SOUTH);root.add(content,BorderLayout.CENTER);
        switch(name){case "Browse menu" -> browse();case "My orders","Manage orders" -> orderPage();case "Drivers" -> driverPage();default -> throw new IllegalArgumentException("Unknown screen");}
        root.revalidate();root.repaint();
    }
    private void safe(Runnable action) {
        try {action.run();}
        catch(RuntimeException e){
            if(message!=null){message.setForeground(new Color(168,60,45));message.setText(e.getMessage());}
            else if(!GraphicsEnvironment.isHeadless()) JOptionPane.showMessageDialog(root,e.getMessage(),"Action failed",JOptionPane.ERROR_MESSAGE);
        }
    }
    private void status(String text){message.setForeground(GREEN);message.setText(text);}
    private record RestaurantChoice(String id,String name){@Override public String toString(){return name+" ("+id+")";}}

    private void browse(){
        List<RestaurantChoice> choices=services.catalog.getOpenRestaurants().stream().map(r->new RestaurantChoice(r.getId(),r.getName())).toList();
        JPanel browse=card(new BorderLayout(0,12)); JPanel head=column(WHITE);
        add(head,label("Choose a restaurant",18,true,TEXT));gap(head,8);
        JComboBox<RestaurantChoice> restaurants=combo(choices.toArray(RestaurantChoice[]::new)); restaurants.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));
        add(head,restaurants);gap(head,10);add(head,subtle("Available menu items"));browse.add(head,BorderLayout.NORTH);
        JTable food=table("Item","Price"); food.setName("menu.table"); browse.add(scroll(food),BorderLayout.CENTER);
        JSpinner quantity=new JSpinner(new SpinnerNumberModel(1,1,999,1));quantity.setName("menu.quantity");quantity.setPreferredSize(new Dimension(64,34));
        JPanel cartCard=card(new BorderLayout(0,10));cartCard.setPreferredSize(new Dimension(345,0));
        cartCard.add(label("Your order",18,true,TEXT),BorderLayout.NORTH);
        JPanel cartContent=panel(new BorderLayout(0,9),WHITE);
        JTable basket=table("Item","Qty","Amount"); basket.setPreferredScrollableViewportSize(new Dimension(295,105));
        JScrollPane cartScroll=scroll(basket); cartScroll.setPreferredSize(new Dimension(295,112));
        JPanel basketPanel=panel(new BorderLayout(),WHITE);
        basketPanel.add(cartScroll,BorderLayout.CENTER); JLabel subtotal=label("Subtotal  0.00 NIS",18,true,GREEN);
        JButton remove=button("Remove",false,()->safe(()->{int r=basket.getSelectedRow();require(r>=0,"Select a cart item first");
            String id=new ArrayList<>(cart.keySet()).get(r);cart.remove(id);refreshCart(basket,subtotal);}));
        basketPanel.add(row(remove,subtotal),BorderLayout.SOUTH);cartContent.add(basketPanel,BorderLayout.NORTH);
        JPanel form=column(WHITE);
        JTextField city=input(""),street=input(""),building=input(""),distance=input("0");
        city.setName("order.city");street.setName("order.street");building.setName("order.building");distance.setName("order.distance");
        field(form,"City (delivery zone)",city);field(form,"Street",street);field(form,"Building",building);
        field(form,"Distance (km)",distance);
        JComboBox<String> type=combo(new String[]{"Standard","Express","Scheduled"});field(form,"Order type",type);
        JTextField when=input("");when.setToolTipText("ISO-8601, e.g. 2027-01-01T12:00:00+02:00");
        JPanel schedule=column(WHITE);field(schedule,"Scheduled delivery (ISO-8601)",when);add(form,schedule);schedule.setVisible(false);
        type.addActionListener(e->{schedule.setVisible("Scheduled".equals(type.getSelectedItem()));form.revalidate();});
        JScrollPane fs= new JScrollPane(form);fs.setBorder(null);fs.getViewport().setBackground(WHITE);fs.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        cartContent.add(fs,BorderLayout.CENTER);cartCard.add(cartContent,BorderLayout.CENTER);
        JButton place=button("Place order",true,()->safe(()->{
            require(restaurantId!=null,"Choose a restaurant");require(!cart.isEmpty(),"Add at least one menu item");
            OrderType orderType=switch((String)type.getSelectedItem()){
                case "Express" -> new ExpressOrder();
                case "Scheduled" -> {try{yield new ScheduledOrder(OffsetDateTime.parse(when.getText().trim()).toInstant());}
                    catch(DateTimeParseException ex){throw new IllegalArgumentException("Enter a scheduled date, time and UTC offset");}}
                default -> new StandardOrder();
            };
            Order order=services.orders.placeOrder(user,restaurantId,new LinkedHashMap<>(cart),
                    city.getText().trim()+";"+street.getText().trim()+";"+building.getText().trim(),orderType,decimal(distance.getText(),"distance"));
            selectedOrder=order.getId();cart.clear();open("My orders");status("Order placed. Calculate your bill to continue.");
        }));cartCard.add(place,BorderLayout.SOUTH);
        Runnable load=()->{
            RestaurantChoice selected=(RestaurantChoice)restaurants.getSelectedItem();
            String id=selected==null?null:selected.id();
            if(!Objects.equals(restaurantId,id)){cart.clear();restaurantId=id;}
            menu=id==null?List.of():services.catalog.getAvailableMenu(id);
            fill(food,menu.stream().map(m->new Object[]{m.getName(),money(m.getPrice())}).toList());refreshCart(basket,subtotal);
        };
        for(RestaurantChoice c:choices)if(c.id().equals(restaurantId))restaurants.setSelectedItem(c);
        restaurants.addActionListener(e->safe(load));load.run();
        browse.add(row(label("Quantity",13,true,TEXT),quantity,button("Add to order",true,()->safe(()->{
            int r=food.getSelectedRow();require(r>=0,"Select a menu item first");
            String id=menu.get(r).getId();cart.merge(id,(Integer)quantity.getValue(),Integer::sum);refreshCart(basket,subtotal);status("Item added.");
        }))),BorderLayout.SOUTH);
        body.add(browse,BorderLayout.CENTER);body.add(cartCard,BorderLayout.EAST);
    }
    private void refreshCart(JTable basket,JLabel subtotal) {
        List<Object[]> rows=new ArrayList<>();BigDecimal total=BigDecimal.ZERO;
        for(var entry:cart.entrySet()){
            MenuItem m=menu.stream().filter(x->x.getId().equals(entry.getKey())).findFirst().orElse(null);
            if(m==null)continue;
            BigDecimal amount=m.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            total=total.add(amount);rows.add(new Object[]{m.getName(),entry.getValue(),money(amount)});
        }
        fill(basket,rows);subtotal.setText("Subtotal  "+money(total));
    }

    private void orderPage(){
        boolean manager=user.getRole()==Role.MANAGER;
        List<Order> list=services.visibleOrders(user);
        JPanel left=card(new BorderLayout(0,12));
        JPanel title=panel(new BorderLayout(),WHITE);title.add(label(manager?"Order queue":"Order history",18,true,TEXT),BorderLayout.WEST);
        title.add(subtle(list.size()+" orders"),BorderLayout.EAST);left.add(title,BorderLayout.NORTH);
        JTable t=table("Order","Restaurant","Status","Payment");t.setName("orders.table");
        fill(t,list.stream().map(o->new Object[]{o.getId().substring(0,Math.min(8,o.getId().length())),o.getRestaurantId(),clean(o.getStatus()),clean(o.getPaymentStatus())}).toList());
        t.getColumnModel().getColumn(0).setPreferredWidth(90);t.getColumnModel().getColumn(2).setPreferredWidth(145);
        left.add(scroll(t),BorderLayout.CENTER);
        JPanel details=card(new BorderLayout(0,12));details.setPreferredSize(new Dimension(410,0));
        body.add(left,BorderLayout.CENTER);body.add(details,BorderLayout.EAST);
        Runnable selection=()->{
            int r=t.getSelectedRow();details.removeAll();
            if(r<0){details.add(subtle("Select an order to see details."),BorderLayout.NORTH);}
            else{Order o=services.orders.getOrder(user,list.get(r).getId());selectedOrder=o.getId();renderDetails(details,o,manager);}
            details.revalidate();details.repaint();
        };
        t.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting())safe(selection);});
        if(!list.isEmpty()){
            int i=0;for(int j=0;j<list.size();j++)if(list.get(j).getId().equals(selectedOrder))i=j;
            t.setRowSelectionInterval(i,i);
        }else selection.run();
    }
    private void renderDetails(JPanel p,Order o,boolean manager){
        JPanel title=column(WHITE);add(title,label("Order details",18,true,TEXT));gap(title,6);
        JTextField id=input(o.getId());id.setEditable(false);id.setFont(new Font("SansSerif",Font.PLAIN,12));add(title,id);
        gap(title,10);add(title,label(clean(o.getStatus()),20,true,GREEN));p.add(title,BorderLayout.NORTH);
        JPanel info=column(WHITE);
        add(info,subtle("Customer: "+o.getCustomerUsername()));gap(info,3);
        add(info,subtle("Restaurant: "+o.getRestaurantId()+"   |   "+clean(o.getType().name())));gap(info,3);
        JTextArea address=new JTextArea("Address: "+o.getDeliveryAddress().replace(';',','));address.setEditable(false);address.setLineWrap(true);address.setWrapStyleWord(true);address.setBackground(WHITE);address.setForeground(MUTED);address.setFont(new Font("SansSerif",Font.PLAIN,13));address.setMaximumSize(new Dimension(Integer.MAX_VALUE,48));add(info,address);
        add(info,subtle("Driver: "+clean(o.getDriverId())+"   |   "+o.getDistanceKm()+" km"));gap(info,6);
        if(o.getType().scheduledTime()!=null){add(info,subtle("Scheduled: "+o.getType().scheduledTime()));gap(info,5);}
        JTable items=table("Item","Qty","Amount");fill(items,o.getItems().stream().map(i->new Object[]{i.name(),i.quantity(),money(i.subtotal())}).toList());
        JScrollPane is=scroll(items);is.setPreferredSize(new Dimension(350,Math.min(150,32+39*o.getItems().size())));is.setMaximumSize(new Dimension(Integer.MAX_VALUE,Math.min(150,32+39*o.getItems().size())));add(info,is);gap(info,10);
        add(info,label("Subtotal: "+money(o.getTotal()),15,true,TEXT));gap(info,4);
        if(o.getBill()!=null){
            Bill b=o.getBill();add(info,subtle("Delivery: "+money(b.deliveryFee())+"   |   Discount: "+money(b.discount())));gap(info,4);
            add(info,label("Total: "+money(b.total()),19,true,GREEN));gap(info,4);add(info,subtle("Pricing: "+clean(b.pricing())));
        }else add(info,subtle("No bill calculated yet."));
        gap(info,9);add(info,label("Payment: "+clean(o.getPaymentStatus()),14,true,TEXT));
        JScrollPane sv=new JScrollPane(info);sv.setBorder(null);sv.getViewport().setBackground(WHITE);
        p.add(sv,BorderLayout.CENTER);
        JPanel actions=column(WHITE);if(manager)managerActions(actions,o);else customerActions(actions,o);
        p.add(actions,BorderLayout.SOUTH);
    }
    private void change(Order order,String msg){selectedOrder=order.getId();open(screen);status(msg);}
    private void customerActions(JPanel actions,Order o) {
        String id=o.getId();
        if(o.getStatus()==OrderStatus.PENDING&&o.getBill()==null){
            JTextField distance=input(o.getDistanceKm().toPlainString());field(actions,"Delivery distance (km)",distance);
            JComboBox<String> pricing=combo(new String[]{"Normal","Peak hour","Express","Promotional (10%)"});field(actions,"Pricing strategy",pricing);
            add(actions,button("Calculate bill",true,()->safe(()->{
                PricingStrategy strategy=switch(pricing.getSelectedIndex()){
                    case 1->PricingStrategy.PEAK_HOUR;case 2->PricingStrategy.EXPRESS;
                    case 3->PricingStrategy.promotional(DiscountStrategy.percentage(BigDecimal.TEN));default->PricingStrategy.NORMAL;
                };
                change(services.checkout.priceOrder(user,id,decimal(distance.getText(),"distance"),strategy),"Bill calculated.");
            })));
        }else if(o.getBill()!=null && o.getPaymentStatus()==PaymentStatus.UNPAID
                && o.getStatus()!=OrderStatus.CANCELLED && o.getStatus()!=OrderStatus.DELIVERED){
            JTextField cash=input(o.getBill().total().toPlainString());field(actions,"Cash received (NIS)",cash);
            add(actions,button("Record cash payment",true,()->safe(()->change(services.checkout.payCash(user,id,decimal(cash.getText(),"cash amount")),"Cash payment recorded."))));
        }
        if(o.getStatus()==OrderStatus.PENDING){gap(actions,9);add(actions,button("Cancel order",false,()->safe(()->{
            if(JOptionPane.showConfirmDialog(root,"Cancel this order?","Cancel order",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)
                change(services.orders.cancelOrder(user,id),"Order cancelled.");
        })));}
    }
    private void managerActions(JPanel actions,Order o){
        String id=o.getId();String next="";Function<String,Order> step=null;
        switch(o.getStatus()){
            case PENDING -> {next="Confirm order";step=x->services.orders.confirmOrder(user,x);}
            case CONFIRMED -> {next="Start preparation";step=x->services.orders.startPreparation(user,x);}
            case PREPARING -> {next="Mark ready";step=x->services.orders.markReady(user,x);}
            case READY -> {if(o.getDriverId()!=null){next="Send out for delivery";step=x->services.orders.sendOutForDelivery(user,x);}}
            case OUT_FOR_DELIVERY -> {next="Mark delivered";step=x->services.orders.markDelivered(user,x);}
            default -> {}
        }
        if(o.canAssignDriver()){
            JComboBox<String> choice=combo(new String[]{"Nearest driver","Fastest driver"});field(actions,"Driver selection strategy",choice);
            add(actions,button("Assign driver",false,()->safe(()->change(services.assignments.assignDriver(user,id,
                    choice.getSelectedIndex()==0?new NearestDriverStrategy():new FastestDriverStrategy()),"Driver assigned."))));gap(actions,10);
        }
        if(step!=null){Function<String,Order> run=step;add(actions,button(next,true,()->safe(()->change(run.apply(id),"Order status updated."))));}
    }
    private void driverPage(){
        List<Driver> drivers=services.assignments.getDrivers(user);
        JPanel cards=panel(new GridLayout(1,3,12,0),LIGHT);
        for(DriverStatus s:DriverStatus.values()){
            JPanel c=card(new BorderLayout());c.add(subtle(clean(s)),BorderLayout.NORTH);
            c.add(label(Long.toString(drivers.stream().filter(d->d.status()==s).count()),30,true,GREEN),BorderLayout.CENTER);cards.add(c);
        }
        body.add(cards,BorderLayout.NORTH);
        JPanel c=card(new BorderLayout(0,14));c.add(label("Driver roster",18,true,TEXT),BorderLayout.NORTH);
        JTable t=table("ID","Driver","Status","Restaurant","Distance","Pickup","Type");
        fill(t,drivers.stream().map(d->new Object[]{d.id(),d.name(),clean(d.status()),d.restaurantId(),d.distanceKm()+" km",d.pickupMinutes()+" min",clean(d.type().name())}).toList());
        c.add(scroll(t),BorderLayout.CENTER);body.add(c,BorderLayout.CENTER);
    }

    private static void layout(Component component){
        if(component instanceof Container c){c.doLayout();for(Component child:c.getComponents())layout(child);}
    }
    private void capture(Path file) throws Exception{
        root.setSize(1280,820);layout(root);
        BufferedImage img=new BufferedImage(1280,820,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);root.printAll(g);g.dispose();ImageIO.write(img,"PNG",file.toFile());
    }
    private static <T extends Component> T find(Component root,Class<T> type,String name) {
        if(type.isInstance(root) && name.equals(root.getName())) return type.cast(root);
        if(root instanceof Container container) for(Component child:container.getComponents()){
            T found=find(child,type,name);if(found!=null)return found;
        }
        return null;
    }
    private static JButton findButton(Component root,String text) {
        if(root instanceof JButton b && text.equals(b.getText())) return b;
        if(root instanceof Container c)for(Component child:c.getComponents()){
            JButton found=findButton(child,text);if(found!=null)return found;
        }
        return null;
    }
    private void click(String text){JButton b=findButton(root,text);require(b!=null,"Missing button: "+text);b.doClick(0);}
    private void text(String name,String value){JTextField f=find(root,JTextField.class,name);require(f!=null,"Missing field: "+name);f.setText(value);}
    private void demoLogin(String name,String password){text("login.username",name);text("login.password",password);click("Sign in");require(user!=null,"Login failed");}
    // Only for test/preview on isolated demo data; never run against live data.
    private static void preview(Path data,Path output) throws Exception{
        var app=new SmartFoodGui(new Services(data,true));
        app.capture(output.resolve("01-login.png"));
        app.demoLogin("customer","customer123");
        JTable menu=find(app.root,JTable.class,"menu.table");menu.setRowSelectionInterval(0,0);
        JSpinner quantity=find(app.root,JSpinner.class,"menu.quantity");quantity.setValue(2);app.click("Add to order");
        menu.setRowSelectionInterval(1,1);quantity.setValue(1);app.click("Add to order");
        require(app.cart.size()==2,"Cart test failed");
        app.text("order.city","Nablus");app.text("order.street","Main Street");app.text("order.building","12");app.text("order.distance","2");
        app.capture(output.resolve("02-customer.png"));
        app.click("Place order");
        require("My orders".equals(app.screen),"Place order failed");
        String id=app.selectedOrder;
        app.click("Calculate bill");
        Order priced=app.services.orders.getOrder(app.user,id);
        require(priced.getBill()!=null && priced.getBill().total().compareTo(new BigDecimal("50.50"))==0,"Pricing test failed");
        app.capture(output.resolve("03-tracking-payment.png"));
        app.click("Record cash payment");
        require(app.services.orders.getOrder(app.user,id).getPaymentStatus()==PaymentStatus.PAID,"Payment test failed");
        app.click("Sign out");
        app.demoLogin("manager","manager123");
        app.click("Confirm order");app.click("Start preparation");app.click("Mark ready");
        require(app.services.orders.getOrder(app.user,id).getStatus()==OrderStatus.READY,"Status progression failed");
        app.capture(output.resolve("04-manager.png"));
        app.click("Assign driver");app.click("Drivers");app.capture(output.resolve("05-drivers.png"));
        app.click("Manage orders");app.click("Send out for delivery");app.click("Mark delivered");
        require(new FileOrderRepository(data.resolve("orders.txt")).findById(id).orElseThrow().getStatus()==OrderStatus.DELIVERED,"File persistence test failed");
        System.out.println("PASS: Swing buttons, login, menu, cart, place order, pricing, payment, manager transitions, driver assignment, delivery and persistence.");
    }
}
