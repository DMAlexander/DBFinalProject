package cpsc4620;

import java.io.IOException;
import java.sql.*;
import java.sql.Date;
import java.util.*;

/*
 * This file is where you will implement the methods needed to support this application.
 * You will write the code to retrieve and save information to the database and use that
 * information to build the various objects required by the applicaiton.
 * 
 * The class has several hard coded static variables used for the connection, you will need to
 * change those to your connection information
 * 
 * This class also has static string variables for pickup, delivery and dine-in. 
 * DO NOT change these constant values.
 * 
 * You can add any helper methods you need, but you must implement all the methods
 * in this class and use them to complete the project.  The autograder will rely on
 * these methods being implemented, so do not delete them or alter their method
 * signatures.
 * 
 * Make sure you properly open and close your DB connections in any method that
 * requires access to the DB.
 * Use the connect_to_db below to open your connection in DBConnector.
 * What is opened must be closed!
 */

/*
 * A utility class to help add and retrieve information from the database
 */

public final class DBNinja {
	private static Connection conn;

	// DO NOT change these variables!
	public final static String pickup = "pickup";
	public final static String delivery = "delivery";
	public final static String dine_in = "dinein";

	public final static String size_s = "Small";
	public final static String size_m = "Medium";
	public final static String size_l = "Large";
	public final static String size_xl = "XLarge";

	public final static String crust_thin = "Thin";
	public final static String crust_orig = "Original";
	public final static String crust_pan = "Pan";
	public final static String crust_gf = "Gluten-Free";

	public enum order_state {
		PREPARED,
		DELIVERED,
		PICKEDUP
	}


	private static boolean connect_to_db() throws SQLException, IOException 
	{

		try {
			conn = DBConnector.make_connection();
			return true;
		} catch (SQLException e) {
			return false;
		} catch (IOException e) {
			return false;
		}

	}

	public static void addOrder(Order o) throws SQLException, IOException 
	{
		/*
		 * add code to add the order to the DB. Remember that we're not just
		 * adding the order to the order DB table, but we're also recording
		 * the necessary data for the delivery, dinein, pickup, pizzas, toppings
		 * on pizzas, order discounts and pizza discounts.
		 * 
		 * This is a KEY method as it must store all the data in the Order object
		 * in the database and make sure all the tables are correctly linked.
		 * 
		 * Remember, if the order is for Dine In, there is no customer...
		 * so the cusomter id coming from the Order object will be -1.
		 * 
		 */
        connect_to_db();
		
		// Add order to DB and send to database via SQL
		int orderID = -1;
		String orderTablesql = "INSERT INTO ordertable " +
					"(customer_custID, ordertable_OrderType, " +
					"ordertable_OrderDateTime, ordertable_CustPrice, ordertable_BusPrice, ordertable_isComplete)" +
					"VALUES (?, ?, ?, ?, ?, ?)";

		try {
			PreparedStatement OrdertableOS;
			OrdertableOS = conn.prepareStatement(orderTablesql, Statement.RETURN_GENERATED_KEYS);
			if (o.getCustID() == -1) {
            	OrdertableOS.setNull(1, java.sql.Types.INTEGER);
			} else {
				OrdertableOS.setInt(1, o.getCustID());
			}
            OrdertableOS.setString(2, o.getOrderType());
            OrdertableOS.setString(3, o.getDate());
            OrdertableOS.setDouble(4, o.getCustPrice());
            OrdertableOS.setDouble(5, o.getBusPrice());
            OrdertableOS.setBoolean(6, o.getIsComplete());
            OrdertableOS.executeUpdate();

			ResultSet rs = OrdertableOS.getGeneratedKeys();
			if (rs.next()) {
				orderID = rs.getInt(1);
			}

        } catch (SQLException e) {
            e.printStackTrace();
        }

		final int finalOrderID = orderID;

		if (o instanceof DineinOrder) {
			DineinOrder dineinOrder = (DineinOrder) o;
			String sql = "INSERT INTO dinein (ordertable_OrderID, dinein_TableNum) " +
				"VALUES (?, ?)";
			PreparedStatement os = conn.prepareStatement(sql);
			os.setInt(1, finalOrderID);
			os.setInt(2, dineinOrder.getTableNum());
			os.executeUpdate();
		}

		if (o instanceof PickupOrder) {
			PickupOrder pickupOrder = (PickupOrder) o;
			String sql = "INSERT INTO pickup (ordertable_OrderID, pickup_IsPickedUp) " +
				"VALUES (?, ?)";

			try {
				PreparedStatement os = conn.prepareStatement(sql);
				os.setInt(1, finalOrderID);
				os.setBoolean(2, pickupOrder.getIsPickedUp());
				os.executeUpdate();
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}

		if (o instanceof DeliveryOrder) {
			DeliveryOrder deliveryOrder = (DeliveryOrder) o;
			String address = deliveryOrder.getAddress();
			String sql = "INSERT INTO delivery (ordertable_OrderID, delivery_HouseNum, delivery_Street, " +
				"delivery_City, delivery_State, delivery_Zip, delivery_IsDelivered) " +
				"VALUES (?, ?, ?, ?, ?, ?, ?)";
			if (address != null && !address.isEmpty()) {
				String[] parts = address.split("\t");
				int houseNum = Integer.parseInt(parts[0].trim());
				String street = parts[1].trim();
				String city = parts[2].trim();
				String state = parts[3].trim();
				int zip = Integer.parseInt(parts[4].trim());
				boolean isDelivered = getIsDelivered(finalOrderID);

				try {
			 		PreparedStatement os = conn.prepareStatement(sql);
			 		os.setInt(1, finalOrderID);
			 		os.setInt(2, houseNum);
				 	os.setString(3, street);
					os.setString(4, city);
			 		os.setString(5, state);
			 		os.setInt(6, zip);
				 	os.setBoolean(7, isDelivered);
					os.executeUpdate();
			 	} catch (SQLException e) {
				 	e.printStackTrace();
				}
			}
		}

		ArrayList<Discount> orderDiscountList = o.getDiscountList();
		if (orderDiscountList != null) {
			orderDiscountList.forEach((discount) -> {
				String orderDiscountSQL = "INSERT INTO order_discount " +
					"(ordertable_OrderID, discount_DiscountID)" +
					"VALUES (?, ?)";

				try {
					PreparedStatement orderTableOS = conn.prepareStatement(orderDiscountSQL);
					orderTableOS.setInt(1, finalOrderID);
					orderTableOS.setInt(2, discount.getDiscountID());
					orderTableOS.executeUpdate();
				} catch (SQLException e) {
					e.printStackTrace();
				}
			});
		}


		ArrayList<Pizza> pizzaList = o.getPizzaList();
		if (pizzaList != null) {
			pizzaList.forEach((pizza) -> {
			int pizzaId = -1;
			String pizzaTablesql = "INSERT INTO pizza " +
					"(pizza_Size, pizza_CrustType, pizza_PizzaState, " +
					"pizza_PizzaDate, pizza_CustPrice, pizza_BusPrice, ordertable_OrderID)" +
					"VALUES (?, ?, ?, ?, ?, ?, ?)";

			try {
				PreparedStatement PizzatableOS;
				PizzatableOS = conn.prepareStatement(pizzaTablesql, Statement.RETURN_GENERATED_KEYS);
				PizzatableOS.setString(1, pizza.getSize());
				PizzatableOS.setString(2, pizza.getCrustType());
				PizzatableOS.setString(3, pizza.getPizzaState());
				PizzatableOS.setString(4, pizza.getPizzaDate());
				PizzatableOS.setDouble(5, pizza.getCustPrice());
				PizzatableOS.setDouble(6, pizza.getBusPrice());
				PizzatableOS.setInt(7, finalOrderID);
				PizzatableOS.executeUpdate();

				ResultSet rs = PizzatableOS.getGeneratedKeys();
				if (rs.next()) {
					pizzaId = rs.getInt(1);
				}

			} catch (SQLException e) {
				e.printStackTrace();
			}

			final int finalPizzaID = pizzaId;

			ArrayList<Discount> pizzaDiscountList = pizza.getDiscounts();
			if (pizzaDiscountList != null) {
				pizzaDiscountList.forEach((discount) -> {
					String pizzaDiscountSQL = "INSERT INTO pizza_discount " +
						"(pizza_pizzaID, discount_DiscountID)" +
						"VALUES (?, ?)";

					try {
						PreparedStatement PizzatableOS = conn.prepareStatement(pizzaDiscountSQL);
						PizzatableOS.setInt(1, finalPizzaID);
						PizzatableOS.setInt(2, discount.getDiscountID());
						PizzatableOS.executeUpdate();
					} catch (SQLException e) {
						e.printStackTrace();
					}
				});
			}
			
			ArrayList<Topping> toppingList = pizza.getToppings();
				if (toppingList != null) {
					toppingList.forEach((topping) -> {
						try {
							String pizzaToppingSql = "INSERT INTO pizza_topping " +
							"(pizza_PizzaID, topping_TopID) " +
							"VALUES (?, ?)";
							PreparedStatement pizzaToppingOS = conn.prepareStatement(pizzaToppingSql);
							pizzaToppingOS.setInt(1, finalPizzaID);
							pizzaToppingOS.setInt(2, topping.getTopID());
							pizzaToppingOS.executeUpdate();
						} catch (SQLException e) {
							e.printStackTrace();
						}

						int isDouble = topping.getDoubled() ? 2 : 1;
						String columnSize = "";

						if (pizza.getSize().equalsIgnoreCase(size_s)) {
							columnSize = "t.topping_SmallAMT";
						} else if (pizza.getSize().equalsIgnoreCase(size_m)) {
							columnSize = "t.topping_MedAMT";
						} else if (pizza.getSize().equalsIgnoreCase(size_l)) {
							columnSize = "t.topping_LgAMT";
						} else if (pizza.getSize().equalsIgnoreCase(size_xl)) {
							columnSize = "t.topping_XLAMT";
						}

						String sql2 = "UPDATE topping t " +
						"SET t.topping_CurINVT = GREATEST(t.topping_CurINVT - (" + columnSize + " * " + isDouble + "), 0) " + // Check to make sure a topping inventory never goes negative
						"WHERE t.topping_TopID = ?";

						try {
							PreparedStatement os;
							os = conn.prepareStatement(sql2);
							os.setInt(1, topping.getTopID());
							os.executeUpdate();

						} catch (SQLException e) {
							e.printStackTrace();
						}
					});
				}
			});
		}

		conn.close();
	}
	
	public static int addPizza(java.util.Date d, int orderID, Pizza p) throws SQLException, IOException
	{
		/*
		 * Add the code needed to insert the pizza into into the database.
		 * Keep in mind you must also add the pizza discounts and toppings 
		 * associated with the pizza.
		 * 
		 * NOTE: there is a Date object passed into this method so that the Order
		 * and ALL its Pizzas can be assigned the same DTS.
		 * 
		 * This method returns the id of the pizza just added.
		 * 
		 */
        connect_to_db();
		int pizzaId = -1;

		String sql = "INSERT INTO pizza " +
					"(pizza_Size, pizza_CrustType, pizza_PizzaState, " +
					"pizza_PizzaDate, pizza_CustPrice, pizza_BusPrice, ordertable_OrderID)" +
					"VALUES (?, ?, ?, ?, ?, ?, ?)";

		try {
			PreparedStatement os;
			os = conn.prepareStatement(sql);
            os.setString(1, p.getSize());
            os.setString(2, p.getCrustType());
            os.setString(3, p.getPizzaState());
            os.setDate(4, (Date) d);
            os.setDouble(5, p.getCustPrice());
            os.setDouble(6, p.getBusPrice());
            os.setInt(7, orderID);
            os.executeUpdate();

			try (ResultSet rset = os.getGeneratedKeys()) {
				if (rset.next()) {
					pizzaId = rset.getInt(1);
				}
			}
		} catch (Exception e) {
            e.printStackTrace();
        }

		// Also need to add pizza discounts and toppings associated with pizza
		String discountSQL = "INSERT INTO pizza_discount pd " +
			"LEFT JOIN pizza p on pd.pizza_PizzaID = p.pizza_PizzaID " +
			"WHERE pd.pizza_PizzaID = ?";

		try {
			PreparedStatement os;
			os = conn.prepareStatement(discountSQL);
            os.setInt(1, pizzaId);
            os.executeUpdate();
		} catch (Exception e) {
            e.printStackTrace();
        }

		String toppingSQL = "INSERT INTO pizza_topping pt " +
			"LEFT JOIN pizza p on pt.pizza_PizzaID = p.pizza_PizzaID " +
			"WHERE pt.pizza_PizzaID = ?";

		try {
			PreparedStatement os;
			os = conn.prepareStatement(toppingSQL);
            os.setInt(1, pizzaId);
            os.executeUpdate();
		} catch (Exception e) {
            e.printStackTrace();
        }

        conn.close();
        return pizzaId;
	}
	
	public static int addCustomer(Customer c) throws SQLException, IOException
	 {
		/*
		 * This method adds a new customer to the database.
		 * 
		 */
//		 return -1;
         connect_to_db();
		String sql = "INSERT INTO customer " +
					"(customer_FName, customer_LName, customer_PhoneNum) " +
					"VALUES (?, ?, ?)";

         try {
             PreparedStatement os;
             os = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
             os.setString(1, c.getFName());
             os.setString(2, c.getLName());
             os.setString(3, c.getPhone());
             os.executeUpdate();
             ResultSet rset = os.getGeneratedKeys();
             if (rset.next()) {
                 return rset.getInt(1);
             }
         } catch (SQLException e) {
             e.printStackTrace();
         }
         conn.close();
         return -1;
	}

	public static void completeOrder(int OrderID, order_state newState ) throws SQLException, IOException
	{
		/*
		 * Mark that order as complete in the database.
		 * Note: if an order is complete, this means all the pizzas are complete as well.
		 * However, it does not mean that the order has been delivered or picked up!
		 *
		 * For newState = PREPARED: mark the order and all associated pizza's as completed
		 * For newState = DELIVERED: mark the delivery status
		 * FOR newState = PICKEDUP: mark the pickup status
		 * 
		 */
        connect_to_db();

		// Prepared
		if (newState == order_state.PREPARED) {

			String sql = "UPDATE ordertable " +
			"SET ordertable_isComplete = 1 " +
			"WHERE ordertable_OrderID = ?";

			try {
				PreparedStatement os3;
				os3 = conn.prepareStatement(sql);
				os3.setInt(1, OrderID);
				os3.executeUpdate();
			} catch (SQLException e) {
				e.printStackTrace();
			}

			String sql2 = "UPDATE pizza " +
			"SET pizza_PizzaState = ? " +
			"WHERE ordertable_OrderID = ?";
			try {
				PreparedStatement os4;
				os4 = conn.prepareStatement(sql2);
				os4.setString(1, "COMPLETED");
				os4.setInt(2, OrderID);
				os4.executeUpdate();
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}

		// Delivered
		else if (newState == order_state.DELIVERED) {
			String sql = "UPDATE delivery " +
			"SET delivery_IsDelivered = 1 " +
			"WHERE ordertable_OrderID = ?";

			try {
				PreparedStatement os3;
				os3 = conn.prepareStatement(sql);
				os3.setInt(1, OrderID);
				os3.executeUpdate();
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}

		// Pickedup
		else if (newState == order_state.PICKEDUP) {
			String sql = "UPDATE pickup " +
			"SET pickup_IsPickedUp = 1 " +
			"WHERE ordertable_OrderID = ?";

			try {
				PreparedStatement os3;
				os3 = conn.prepareStatement(sql);
				os3.setInt(1, OrderID);
				os3.executeUpdate();
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}
		conn.close();
	}


	public static ArrayList<Order> getOrders(int status) throws SQLException, IOException
	 {
	/*
	 * Return an ArrayList of orders.
	 * 	status   == 1 => return a list of open (ie oder is not completed)
	 *           == 2 => return a list of completed orders (ie order is complete)
	 *           == 3 => return a list of all the orders
	 * Remember that in Java, we account for supertypes and subtypes
	 * which means that when we create an arrayList of orders, that really
	 * means we have an arrayList of dineinOrders, deliveryOrders, and pickupOrders.
	 *
	 * You must fully populate the Order object, this includes order discounts,
	 * and pizzas along with the toppings and discounts associated with them.
	 * 
	 * Don't forget to order the data according to their order sequence, ie, order 1, order 2, etc.
	 *
	 */
        connect_to_db();
        ArrayList<Order> orders = new ArrayList<>();
        
        String sql = "SELECT o.ordertable_OrderID, o.customer_CustID, o.ordertable_OrderType, o.ordertable_OrderDateTime, " +
			"o.ordertable_CustPrice, o.ordertable_BusPrice, o.ordertable_isComplete, od.orderTable_OrderID, od.discount_DiscountID, " +
            "d.discount_DiscountID, d.discount_DiscountName, d.discount_Amount, d.discount_IsPercent " +
			"FROM ordertable o " +
            "LEFT JOIN order_discount od ON od.ordertable_OrderID = o.ordertable_OrderID " +
            "LEFT JOIN discount d ON d.discount_DiscountID = od.discount_DiscountID ";
            if (status == 1) {
                sql += "WHERE o.ordertable_isComplete = 0 ";
            }

            if (status == 2) {
                sql += "WHERE o.ordertable_isComplete = 1 ";
            }
			sql += "ORDER BY o.ordertable_OrderID ";


         try {
             PreparedStatement os;
             ResultSet rset;
             os = conn.prepareStatement(sql);
             rset = os.executeQuery();
			 ArrayList<Discount> orderDiscounts = null; // specifically order discounts
			 Order order = null;
             while (rset.next()) {
				orderDiscounts = new ArrayList<>();
				int orderId = rset.getInt("ordertable_OrderID");
				int custId = rset.getInt("customer_CustID");
				String orderType = rset.getString("ordertable_OrderType");
				String orderDateTime = rset.getString("ordertable_OrderDateTime");
				double custPrice = rset.getDouble("ordertable_CustPrice");
				double busPrice = rset.getDouble("ordertable_BusPrice");
				boolean isComplete = rset.getBoolean("ordertable_isComplete");

				if ("dinein".equalsIgnoreCase(orderType)) {
					int tableNum = getTableNum(orderId);
					order = new DineinOrder(orderId, custId, orderDateTime, custPrice, busPrice, isComplete, tableNum);
				}
				else if ("pickup".equalsIgnoreCase(orderType)) {
					boolean pickedUp = getPickupStatus(orderId);
					order = new PickupOrder(orderId, custId, orderDateTime, custPrice, busPrice, pickedUp, isComplete);
				}
				else {
					String address = getDeliveryAddress(orderId);
					boolean isDelivered = getIsDelivered(orderId);
					order = new DeliveryOrder(orderId, custId, orderDateTime, custPrice, busPrice, isComplete, isDelivered, address);
				}

                 orders.add(order);

				 int discountId = rset.getInt("discount_DiscountID");
				 if (!rset.wasNull()) {
					Discount orderDiscount = new Discount(
						discountId,
						rset.getString("discount_DiscountName"),
						rset.getDouble("discount_Amount"),
						rset.getBoolean("discount_IsPercent")
	                );
				 	orderDiscounts.add(orderDiscount);
				 }

                 order.setDiscountList(orderDiscounts);

                 ArrayList<Pizza> pizzas = new ArrayList<>();
                 
                 String sql2 = "SELECT p.pizza_PizzaID, p.pizza_Size, p.pizza_CrustType, p.pizza_PizzaState, p.pizza_PizzaDate, " +
                     "p.pizza_CustPrice, p.pizza_busPrice, p.ordertable_OrderID, d.discount_DiscountID, d.discount_DiscountName, " +
                     "d.discount_Amount, d.discount_IsPercent " +
                     "FROM pizza p " +
                     "LEFT JOIN pizza_discount pd ON pd.pizza_PizzaID = p.pizza_PizzaID " +
                     "LEFT JOIN discount d ON d.discount_DiscountID = pd.discount_DiscountID " +
                     "WHERE p.ordertable_OrderID = ? ";

                 try {
                     PreparedStatement os2;
                     ResultSet rset2;
                     os2 = conn.prepareStatement(sql2);
                     os2.setInt(1, orderId);
                     rset2 = os2.executeQuery();
					 ArrayList<Discount> pizzaDiscounts = new ArrayList<>(); // specifically pizza discounts
                     while (rset2.next()) {
                        int pizzaId = rset2.getInt("pizza_PizzaID");
                        Pizza pizza = new Pizza(
                            pizzaId,
                            rset2.getString("pizza_Size"),
                            rset2.getString("pizza_CrustType"),
							orderId,
							rset2.getString("pizza_PizzaState"),
                            rset2.getString("pizza_PizzaDate"),
                            rset2.getDouble("pizza_CustPrice"),
                            rset2.getDouble("pizza_busPrice")
                        );
                        pizzas.add(pizza);
						
						int pizzaDiscountId = rset2.getInt("discount_DiscountID");
						if (!rset2.wasNull()) {
							Discount pizzaDiscount = new Discount (
								pizzaDiscountId,
								rset2.getString("discount_DiscountName"),
								rset2.getDouble("discount_Amount"),
								rset2.getBoolean("discount_IsPercent")
							);
							pizzaDiscounts.add(pizzaDiscount);
						}
                         pizza.setDiscounts(pizzaDiscounts);

                         ArrayList<Topping> toppings = new ArrayList<>();

                         String sql3 = "SELECT t.topping_TopID, t.topping_TopName, t.topping_SmallAMT, t.topping_MedAMT, t.topping_LgAMT, " +
                             "t.topping_XLAMT, t.topping_CustPrice, t.topping_BusPrice, t.topping_MinINVT, t.topping_CurINVT " +
                             "FROM topping t " +
                             "LEFT JOIN pizza_topping pt ON pt.topping_TopID = t.topping_TopID " +
                             "LEFT JOIN pizza p ON p.pizza_PizzaID = pt.pizza_PizzaID " +
                             "WHERE p.pizza_PizzaID = ? ";

                         try {
                             PreparedStatement os3;
                             ResultSet rset3;
                             os3 = conn.prepareStatement(sql3);
                             os3.setInt(1, pizzaId);
                             rset3 = os3.executeQuery();
                             while (rset3.next()) {
                                 Topping topping = new Topping(
                                     rset3.getInt("topping_TopID"),
                                     rset3.getString("topping_TopName"),
                                     rset3.getDouble("topping_SmallAMT"),
                                     rset3.getInt("topping_MedAMT"),
                                     rset3.getDouble("topping_LgAMT"),
                                     rset3.getDouble("topping_XLAMT"),
                                     rset3.getDouble("topping_CustPrice"),
                                     rset3.getDouble("topping_BusPrice"),
                                     rset3.getInt("topping_MinINVT"),
                                     rset3.getInt("topping_CurINVT")
                                 );
                                 toppings.add(topping);
                             }
                             pizza.setToppings(toppings);
                         } catch (SQLException e) {
                             e.printStackTrace();
                         }
                     }
                     order.setPizzaList(pizzas);
                 } catch (SQLException e) {
                     e.printStackTrace();
                 }
             }
         } catch (SQLException e) {
             e.printStackTrace();
         }

         conn.close();
         return orders;
	}
	
	public static Order getLastOrder() throws SQLException, IOException 
	{
		/*
		 * Query the database for the LAST order added
		 * then return an Order object for that order.
		 * NOTE...there will ALWAYS be a "last order"!
		 */
        connect_to_db();
        Order order = null;
        
        String sql = "SELECT o.ordertable_OrderID, o.customer_CustID, o.ordertable_OrderType, o.ordertable_OrderDateTime, " +
			"o.ordertable_CustPrice, o.ordertable_BusPrice, o.ordertable_isComplete, od.orderTable_OrderID, od.discount_DiscountID, " +
            "d.discount_DiscountID, d.discount_DiscountName, d.discount_Amount, d.discount_IsPercent " +
			"FROM ordertable o " +
            "LEFT JOIN order_discount od ON od.ordertable_OrderID = o.ordertable_OrderID " +
            "LEFT JOIN discount d ON d.discount_DiscountID = od.discount_DiscountID " +
            "ORDER BY o.ordertable_OrderID DESC " +
			"LIMIT 1";


         try {
             PreparedStatement os;
             ResultSet rset;
             os = conn.prepareStatement(sql);
             rset = os.executeQuery();
			 ArrayList<Discount> orderDiscounts = null; // specifically order discounts
             while (rset.next()) {
				orderDiscounts = new ArrayList<>();
				int orderId = rset.getInt("ordertable_OrderID");
				int custId = rset.getInt("customer_CustID");
				String orderType = rset.getString("ordertable_OrderType");
				String orderDateTime = rset.getString("ordertable_OrderDateTime");
				double custPrice = rset.getDouble("ordertable_CustPrice");
				double busPrice = rset.getDouble("ordertable_BusPrice");
				boolean isComplete = rset.getBoolean("ordertable_isComplete");

				if ("dinein".equalsIgnoreCase(orderType)) {
					int tableNum = getTableNum(orderId);
					order = new DineinOrder(orderId, custId, orderDateTime, custPrice, busPrice, isComplete, tableNum);
				}
				else if ("pickup".equalsIgnoreCase(orderType)) {
					boolean pickedUp = getPickupStatus(orderId);
					order = new PickupOrder(orderId, custId, orderDateTime, custPrice, busPrice, pickedUp, isComplete);
				}
				else {
					String address = getDeliveryAddress(orderId);
					boolean isDelivered = getIsDelivered(orderId);
					order = new DeliveryOrder(orderId, custId, orderDateTime, custPrice, busPrice, isComplete, isDelivered, address);
				}

				 int discountId = rset.getInt("discount_DiscountID");
				 if (!rset.wasNull()) {
					Discount orderDiscount = new Discount(
						discountId,
						rset.getString("discount_DiscountName"),
						rset.getDouble("discount_Amount"),
						rset.getBoolean("discount_IsPercent")
	                );
				 	orderDiscounts.add(orderDiscount);
				 }

                 order.setDiscountList(orderDiscounts);

                 ArrayList<Pizza> pizzas = new ArrayList<>();
                 
                 String sql2 = "SELECT p.pizza_PizzaID, p.pizza_Size, p.pizza_CrustType, p.pizza_PizzaState, p.pizza_PizzaDate, " +
                     "p.pizza_CustPrice, p.pizza_busPrice, p.ordertable_OrderID, d.discount_DiscountID, d.discount_DiscountName, " +
                     "d.discount_Amount, d.discount_IsPercent " +
                     "FROM pizza p " +
                     "LEFT JOIN pizza_discount pd ON pd.pizza_PizzaID = p.pizza_PizzaID " +
                     "LEFT JOIN discount d ON d.discount_DiscountID = pd.discount_DiscountID " +
                     "WHERE p.ordertable_OrderID = ? ";

                 try {
                     PreparedStatement os2;
                     ResultSet rset2;
                     os2 = conn.prepareStatement(sql2);
                     os2.setInt(1, orderId);
                     rset2 = os2.executeQuery();
					 ArrayList<Discount> pizzaDiscounts = new ArrayList<>(); // specifically pizza discounts
                     while (rset2.next()) {
                        int pizzaId = rset2.getInt("pizza_PizzaID");
                        Pizza pizza = new Pizza(
                            pizzaId,
                            rset2.getString("pizza_Size"),
                            rset2.getString("pizza_CrustType"),
							orderId,
							rset2.getString("pizza_PizzaState"),
                            rset2.getString("pizza_PizzaDate"),
                            rset2.getDouble("pizza_CustPrice"),
                            rset2.getDouble("pizza_busPrice")
                        );
                        pizzas.add(pizza);
						
						int pizzaDiscountId = rset2.getInt("discount_DiscountID");
						if (!rset2.wasNull()) {
							Discount pizzaDiscount = new Discount (
								pizzaDiscountId,
								rset2.getString("discount_DiscountName"),
								rset2.getDouble("discount_Amount"),
								rset2.getBoolean("discount_IsPercent")
							);
							pizzaDiscounts.add(pizzaDiscount);
						}
                         pizza.setDiscounts(pizzaDiscounts);

                         ArrayList<Topping> toppings = new ArrayList<>();

                         String sql3 = "SELECT t.topping_TopID, t.topping_TopName, t.topping_SmallAMT, t.topping_MedAMT, t.topping_LgAMT, " +
                             "t.topping_XLAMT, t.topping_CustPrice, t.topping_BusPrice, t.topping_MinINVT, t.topping_CurINVT " +
                             "FROM topping t " +
                             "LEFT JOIN pizza_topping pt ON pt.topping_TopID = t.topping_TopID " +
                             "LEFT JOIN pizza p ON p.pizza_PizzaID = pt.pizza_PizzaID " +
                             "WHERE p.pizza_PizzaID = ? ";

                         try {
                             PreparedStatement os3;
                             ResultSet rset3;
                             os3 = conn.prepareStatement(sql3);
                             os3.setInt(1, pizzaId);
                             rset3 = os3.executeQuery();
                             while (rset3.next()) {
                                 Topping topping = new Topping(
                                     rset3.getInt("topping_TopID"),
                                     rset3.getString("topping_TopName"),
                                     rset3.getDouble("topping_SmallAMT"),
                                     rset3.getInt("topping_MedAMT"),
                                     rset3.getDouble("topping_LgAMT"),
                                     rset3.getDouble("topping_XLAMT"),
                                     rset3.getDouble("topping_CustPrice"),
                                     rset3.getDouble("topping_BusPrice"),
                                     rset3.getInt("topping_MinINVT"),
                                     rset3.getInt("topping_CurINVT")
                                 );
                                 toppings.add(topping);
                             }
                             pizza.setToppings(toppings);
                         } catch (SQLException e) {
                             e.printStackTrace();
                         }
                     }
                     order.setPizzaList(pizzas);
                 } catch (SQLException e) {
                     e.printStackTrace();
                 }
             }
         } catch (SQLException e) {
             e.printStackTrace();
         }

         conn.close();
         return order;
	}

	public static ArrayList<Order> getOrdersByDate(String date) throws SQLException, IOException
	 {
		/*
		 * Query the database for ALL the orders placed on a specific date
		 * and return a list of those orders.
		 *  
		 */
         connect_to_db();
		ArrayList<Order> orders = new ArrayList<>();

		String sql = "SELECT ordertable_OrderID, customer_CustID, ordertable_OrderType, ordertable_OrderDateTime " +
			"ordertable_CustPrice, ordertable_BusPrice, ordertable_isComplete " +
			"FROM ordertable " +
			"WHERE ordertable_OrderDateTime = ? " +
			"ORDER BY ordertable_OrderID ";

         try {
             PreparedStatement os;
             ResultSet rset;
             os = conn.prepareStatement(sql);
             os.setString(1, date);
             rset = os.executeQuery();
             while (rset.next()) {
                 Order order = new Order(
                     rset.getInt("ordertable_OrderID"),
                     rset.getInt("customer_CustID"),
                     rset.getString("ordertable_OrderType"),
                     rset.getString("ordertable_OrderDateTime"),
                     rset.getDouble("ordertable_CustPrice"),
                     rset.getDouble("ordertable_BusPrice"),
                     rset.getBoolean("ordertable_isComplete")
                 );

                 orders.add(order);
             }
         } catch (SQLException e) {
             e.printStackTrace();
         }

         conn.close();
         return orders;
	}
		
	public static ArrayList<Discount> getDiscountList() throws SQLException, IOException 
	{
		/* 
		 * Query the database for all the available discounts and 
		 * return them in an arrayList of discounts ordered by discount name.
		 * 
		*/
//		return null;
		connect_to_db();
        ArrayList<Discount> discounts = new ArrayList<>();

		String sql = " SELECT d.discount_DiscountID, d.discount_DiscountName, d.discount_Amount, d.discount_IsPercent " +
		"FROM discount d " +
		"ORDER BY d.discount_DiscountName";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            rset = os.executeQuery();
            while (rset.next()) {
                Discount discount = new Discount(
                    rset.getInt("discount_DiscountID"),
                    rset.getString("discount_DiscountName"),
                    rset.getDouble("discount_Amount"),
                    rset.getBoolean("discount_IsPercent")
                );

                discounts.add(discount);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return discounts;
	}

	public static Discount findDiscountByName(String name) throws SQLException, IOException 
	{
		/*
		 * Query the database for a discount using it's name.
		 * If found, then return an OrderDiscount object for the discount.
		 * If it's not found....then return null
		 *  
		 */
        connect_to_db();

        String sql = " SELECT d.discount_DiscountID, d.discount_DiscountName, d.discount_Amount, d.discount_IsPercent " +
            "FROM discount d " +
            "WHERE d.discount_DiscountName = ? " +
            "ORDER BY d.discount_DiscountName";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setString(1, name);
            rset = os.executeQuery();
            while (rset.next()) {
                Discount discount = new Discount(
                    rset.getInt("discount_DiscountID"),
                    rset.getString("discount_DiscountName"),
                    rset.getDouble("discount_Amount"),
                    rset.getBoolean("discount_IsPercent")
                );
                return discount;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return null;
	}


	public static ArrayList<Customer> getCustomerList() throws SQLException, IOException 
	{
		/*
		 * Query the data for all the customers and return an arrayList of all the customers. 
		 * Don't forget to order the data coming from the database appropriately.
		 * 
		*/
        connect_to_db();
		ArrayList<Customer> customers = new ArrayList<>();

		String sql = "SELECT customer_CustID, customer_FName, customer_LName, customer_PhoneNum " +
		"FROM customer " +
		"ORDER BY customer_LName, customer_FName";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            rset = os.executeQuery();
            while (rset.next()) {
                Customer customer = new Customer(
                    rset.getInt("customer_CustID"),
                    rset.getString("customer_FName"),
                    rset.getString("customer_LName"),
                    rset.getString("customer_PhoneNum")
                );

                customers.add(customer);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return customers;
	}

	public static Customer findCustomerByPhone(String phoneNumber)  throws SQLException, IOException 
	{
		/*
		 * Query the database for a customer using a phone number.
		 * If found, then return a Customer object for the customer.
		 * If it's not found....then return null
		 *
		 */

        connect_to_db();
		String sql = "SELECT customer_CustID, customer_FName, customer_LName, customer_PhoneNum " +
			"FROM customer " +
			"WHERE customer_PhoneNum = ? " +
			"ORDER BY customer_LName, customer_FName";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setString(1, phoneNumber);
            rset = os.executeQuery();
            while (rset.next()) {
                Customer customer = new Customer(
                    rset.getInt("customer_CustID"),
                    rset.getString("customer_FName"),
                    rset.getString("customer_LName"),
                    rset.getString("customer_PhoneNum")
                );

                return customer;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return null;
	}

	public static String getCustomerName(int CustID) throws SQLException, IOException 
	{
		/*
		 * COMPLETED...WORKING Example!
		 * 
		 * This is a helper method to fetch and format the name of a customer
		 * based on a customer ID. This is an example of how to interact with
		 * your database from Java.  
		 * 
		 * Notice how the connection to the DB made at the start of the 
		 *
		 */

		 connect_to_db();

		/* 
		 * an example query using a constructed string...
		 * remember, this style of query construction could be subject to sql injection attacks!
		 * 
		 */
		String cname1 = "";
		String cname2 = "";
		String query = "Select customer_FName, customer_LName From customer WHERE customer_CustID=" + CustID + ";";
		Statement stmt = conn.createStatement();
		ResultSet rset = stmt.executeQuery(query);
		
		while(rset.next())
		{
			cname1 = rset.getString(1) + " " + rset.getString(2); 
		}

		/* 
		* an BETTER example of the same query using a prepared statement...
		* with exception handling
		* 
		*/
		try {
			PreparedStatement os;
			ResultSet rset2;
			String query2;
			query2 = "Select customer_FName, customer_LName From customer WHERE customer_CustID=?;";
			os = conn.prepareStatement(query2);
			os.setInt(1, CustID);
			rset2 = os.executeQuery();
			while(rset2.next())
			{
				cname2 = rset2.getString("customer_FName") + " " + rset2.getString("customer_LName"); // note the use of field names in the getSting methods
			}
		} catch (SQLException e) {
			e.printStackTrace();
			// process the error or re-raise the exception to a higher level
		}

		conn.close();

		return cname1;
		// OR
		// return cname2;

	}


	public static ArrayList<Topping> getToppingList() throws SQLException, IOException 
	{
		/*
		 * Query the database for the aviable toppings and 
		 * return an arrayList of all the available toppings. 
		 * Don't forget to order the data coming from the database appropriately.
		 * 
		 */
        connect_to_db();
		ArrayList<Topping> toppings = new ArrayList<>();

		String sql = "SELECT t.topping_TopID, t.topping_TopName, t.topping_SmallAMT, t.topping_MedAMT, t.topping_LgAMT, " +
			"t.topping_XLAMT, t.topping_CustPrice, t.topping_BusPrice, t.topping_MinINVT, " + 
			"t.topping_CurINVT " +
			"FROM topping t " +
			"WHERE t.topping_CurINVT > 0 " +
			"ORDER BY t.topping_TopName";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            rset = os.executeQuery();
            while (rset.next()) {
                Topping topping = new Topping(
                    rset.getInt("topping_TopID"),
                    rset.getString("topping_TopName"),
                    rset.getDouble("topping_SmallAMT"),
                    rset.getDouble("topping_MedAMT"),
                    rset.getDouble("topping_LgAMT"),
                    rset.getDouble("topping_XLAMT"),
                    rset.getDouble("topping_CustPrice"),
                    rset.getDouble("topping_BusPrice"),
                    rset.getInt("topping_MinINVT"),
                    rset.getInt("topping_CurINVT")
                );
                toppings.add(topping);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return toppings;
	}

	public static Topping findToppingByName(String name) throws SQLException, IOException 
	{
		/*
		 * Query the database for the topping using it's name.
		 * If found, then return a Topping object for the topping.
		 * If it's not found....then return null
		 *  
		 */
        connect_to_db();

		String sql = "SELECT t.topping_TopID, t.topping_TopName, t.topping_SmallAMT, t.topping_MedAMT, t.topping_LgAMT, " +
		"t.topping_XLAMT, t.topping_CustPrice, t.topping_BusPrice, t.topping_MinINVT, " + 
		"t.topping_CurINVT " +
		"FROM topping t " +
		"WHERE t.topping_TopName = ? " +
		"ORDER BY t.topping_TopID";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setString(1, name);
            rset = os.executeQuery();
            if (rset.next()) {
                return new Topping(
                    rset.getInt("topping_TopID"),
                    rset.getString("topping_TopName"),
                    rset.getDouble("topping_SmallAMT"),
                    rset.getDouble("topping_MedAMT"),
                    rset.getDouble("topping_LgAMT"),
                    rset.getDouble("topping_XLAMT"),
                    rset.getDouble("topping_CustPrice"),
                    rset.getDouble("topping_BusPrice"),
                    rset.getInt("topping_MinINVT"),
                    rset.getInt("topping_CurINVT")
                );
            } else {
				return null;
			}
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return null;
	}

	public static ArrayList<Topping> getToppingsOnPizza(Pizza p) throws SQLException, IOException 
	{
		/* 
		 * This method builds an ArrayList of the toppings ON a pizza.
		 * The list can then be added to the Pizza object elsewhere in the
		 */

//		return null;	
        connect_to_db();
		ArrayList<Topping> toppings = new ArrayList<>();

		String sql = "SELECT t.topping_TopID, t.topping_TopName, t.topping_SmallAMT, " +
			"t.topping_MedAMT, t.topping_LgAMT, t.topping_XLAMT, t.topping_CustPrice, t.topping_BusPrice " +
			"t.topping_MinINVT, t.topping_CurINVT " +
			"FROM topping t " + 
			"LEFT JOIN pizza_topping pt ON pt.topping_TopID = t.topping_TopID " +
			"WHERE pt.pizza_PizzaID = ? " +
			"ORDER BY t.topping_TopID ";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setInt(1, p.getPizzaID());

            rset = os.executeQuery();
            while (rset.next()) {
                Topping topping = new Topping(
                    rset.getInt("topping_TopID"),
                    rset.getString("topping_TopName"),
                    rset.getInt("topping_SmallAMT"),
                    rset.getInt("topping_MedAMT"),
                    rset.getInt("topping_LgAMT"),
                    rset.getInt("topping_XLAMT"),
                    rset.getDouble("topping_CustPrice"),
                    rset.getDouble("topping_BusPrice"),
                    rset.getInt("topping_MinINVT"),
                    rset.getInt("topping_CurINVT")
                );
                toppings.add(topping);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return toppings;
	}

	public static void addToInventory(int toppingID, double quantity) throws SQLException, IOException 
	{
		/*
		 * Updates the quantity of the topping in the database by the amount specified.
		 * 
		 * */
        connect_to_db();
		String sql = "UPDATE topping " +
		"SET topping_CurINVT = topping_CurINVT + ? " +
		"WHERE topping_TopID = ? ";

        try {
            PreparedStatement os;

            os = conn.prepareStatement(sql);
            os.setDouble(1, quantity);
            os.setInt(2, toppingID);
            os.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
	}
	
	
	public static ArrayList<Pizza> getPizzas(Order o) throws SQLException, IOException 
	{
		/*
		 * Build an ArrayList of all the Pizzas associated with the Order.
		 * 
		 */
        connect_to_db();
		ArrayList<Pizza> pizzas = new ArrayList<>();

		String sql = " SELECT pizza_PizzaID, pizza_Size, pizza_crustType, pizza_PizzaState, " +
		"pizza_PizzaDate, pizza_custPrice, pizza_BusPrice, ordertable_OrderID  " +
		"FROM pizza p " +
		"LEFT JOIN pizza_topping pt " +
		"WHERE p.ordertable_OrderID = ? " +
		"ORDER BY pz.pizza_PizzaId";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setInt(1, o.getOrderID());

            rset = os.executeQuery();
            while (rset.next()) {
                Pizza pizza = new Pizza(
                    rset.getInt("pizza_pizza_Id"),
                    rset.getString("pizza_Size"),
                    rset.getString("pizza_crustType"),
                    rset.getInt("pizza_PizzaState"),
                    rset.getString("pizza_PizzaDate"),
                    rset.getString("pizza_custPrice"),
                    rset.getDouble("pizza_BusPrice"),
                    rset.getDouble("ordertable_OrderID")
                );
                pizzas.add(pizza);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
		return pizzas;
	}

	public static ArrayList<Discount> getDiscounts(Order o) throws SQLException, IOException 
	{
		/* 
		 * Build an array list of all the Discounts associted with the Order.
		 * 
		 */
        connect_to_db();
		ArrayList<Discount> discounts = new ArrayList<>();

		String sql = " SELECT d.discount_DiscountID, d.discount_DiscountName, d.discount_Amount, d.discount_IsPercent " +
			"FROM discount d " +
			"LEFT JOIN order_discount od ON od.discount_DiscountID = d.discount_DiscountID " +
			"WHERE od.ordertable_OrderID = ? " +
			"ORDER BY pz.discount_discountID";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setInt(1, o.getOrderID());
            rset = os.executeQuery();
            while (rset.next()) {
                Discount discount = new Discount(
                    rset.getInt("discount_DiscountID"),
                    rset.getString("discount_DiscountName"),
                    rset.getDouble("discount_Amount"),
                    rset.getBoolean("discount_IsPercent")
                );
                discounts.add(discount);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
        return discounts;
	}

	public static ArrayList<Discount> getDiscounts(Pizza p) throws SQLException, IOException 
	{
		/* 
		 * Build an array list of all the Discounts associted with the Pizza.
		 * 
		 */
        connect_to_db();
		ArrayList<Discount> discounts = new ArrayList<>();
	
		String sql = "discount_DiscountID, discount_DiscountName, discount_Amount, discount_IsPercent " +
			"FROM discount d " +
			"LEFT JOIN pizza_discount pd ON pd.discount_DiscountID = d.discount_DiscountID " +
			"WHERE p.pizza_PizzaID = ? " +
			"ORDER BY p.pizza_discount ";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setInt(1, p.getPizzaID());
            rset = os.executeQuery();
            while (rset.next()) {
                Discount discount = new Discount(
                    rset.getInt("discount_DiscountID"),
                    rset.getString("discount_DiscountName"),
                    rset.getInt("discount_Amount"),
                    rset.getBoolean("discount_IsPercent")
					);

                discounts.add(discount);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();
		return discounts;
	}

	public static double getBaseCustPrice(String size, String crust) throws SQLException, IOException 
	{
		/* 
		 * Query the database fro the base customer price for that size and crust pizza.
		 * 
		*/
        connect_to_db();
        double custPrice = 0.00;

		String sql = " SELECT b.baseprice_Size,  b.baseprice_CrustPrice, b.baseprice_BusPrice " +
		"FROM baseprice b " +
		"WHERE b.baseprice_Size = ? " +
		"AND b.baseprice_CrustType = ? ";

        try {
            PreparedStatement os;
            ResultSet rset;
            os = conn.prepareStatement(sql);
            os.setString(1, size);
            os.setString(2, crust);
            rset = os.executeQuery();
            while (rset.next()) {
                custPrice = rset.getDouble("baseprice_CrustPrice");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        conn.close();

        return custPrice;
	}

	public static double getBaseBusPrice(String size, String crust) throws SQLException, IOException 
	{
		/* 
		 * Query the database fro the base business price for that size and crust pizza.
		 * 
		*/
		connect_to_db();
        double busPrice = 0.00;

		String sql = " SELECT b.baseprice_BusPrice " +
		"FROM baseprice b " +
		"WHERE b.baseprice_Size = ? " +
		"AND b.baseprice_CrustType = ? ";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			os.setString(1, size);
			os.setString(2, crust);
			rset = os.executeQuery();
			while (rset.next()) {
                busPrice = rset.getDouble("baseprice_BusPrice");
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}

		conn.close();

		return busPrice;
	}

	
	public static void printToppingReport() throws SQLException, IOException
	{
		/*
		 * Prints the ToppingPopularity view. Remember that this view
		 * needs to exist in your DB, so be sure you've run your createViews.sql
		 * files on your testing DB if you haven't already.
		 * 
		 * The result should be readable and sorted as indicated in the prompt.
		 * 
		 * HINT: You need to match the expected output EXACTLY....I would suggest
		 * you look at the printf method (rather that the simple print of println).
		 * It operates the same in Java as it does in C and will make your code
		 * better.
		 * 
		 */
		connect_to_db();

		String sql = "SELECT t.topping_TopName, ToppingCount " +
		"FROM ToppingPopularity t " +
		"ORDER BY ToppingCount DESC";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			rset = os.executeQuery();
			System.out.printf("%-20s%-20s\n","Topping","Topping Count");
			System.out.printf("%-20s%-20s\n","-------","------------");
			while (rset.next()) {
				String topping_topName = rset.getString("topping_TopName");
				Integer ToppingCount = rset.getInt("ToppingCount");
				System.out.printf("%-20s%-20s\n",topping_topName,ToppingCount);
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}

		conn.close();
	}
	
	public static void printProfitByPizzaReport() throws SQLException, IOException 
	{
		/*
		 * Prints the ProfitByPizza view. Remember that this view
		 * needs to exist in your DB, so be sure you've run your createViews.sql
		 * files on your testing DB if you haven't already.
		 * 
		 * The result should be readable and sorted as indicated in the prompt.
		 * 
		 * HINT: You need to match the expected output EXACTLY....I would suggest
		 * you look at the printf method (rather that the simple print of println).
		 * It operates the same in Java as it does in C and will make your code
		 * better.
		 * 
		 */
		connect_to_db();

		String sql = "SELECT pizza_Size, Crust, Profit, OrderMonth " +
		"FROM ProfitByPizza ";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			rset = os.executeQuery();
			System.out.printf("%-20s%-20s%-20s%-20s\n","Pizza Size","Pizza Crust","Profit","Last Order Date");
			System.out.printf("%-20s%-20s%-20s%-20s\n","----------","-----------","------","---------------");
			while (rset.next()) {
				String pizza_Size = rset.getString("pizza_Size");
				String crust = rset.getString("Crust");
				double profit = rset.getDouble("Profit");
				String orderMonth = rset.getString("OrderMonth");
				System.out.printf("%-20s%-20s%-20.2f%-20s\n",pizza_Size,crust,profit,orderMonth);
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}

		conn.close();
	}
	
	public static void printProfitByOrderTypeReport() throws SQLException, IOException
	{
		/*
		 * Prints the ProfitByOrderType view. Remember that this view
		 * needs to exist in your DB, so be sure you've run your createViews.sql
		 * files on your testing DB if you haven't already.
		 * 
		 * The result should be readable and sorted as indicated in the prompt.
		 *
		 * HINT: You need to match the expected output EXACTLY....I would suggest
		 * you look at the printf method (rather that the simple print of println).
		 * It operates the same in Java as it does in C and will make your code
		 * better.
		 * 
		 */
		connect_to_db();

		String sql = "SELECT CustomerType, OrderMonth, TotalOrderPrice, TotalOrderCost, " +
		"Profit FROM ProfitByOrderType " +
		"ORDER BY Profit ";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			rset = os.executeQuery();
			System.out.printf("%-20s%-20s%-20s%-20s%-20s\n","Customer Type","Order Month","Total Order Price","Total Order Cost","Profit");
			System.out.printf("%-20s%-20s%-20s%-20s%-20s\n","-------------","-----------","-----------------","----------------","------");
			double summedOrderPrice = 0;
			double summedOrderCost = 0;
			double summedProfit = 0;
			while (rset.next()) {
				String customerType = rset.getString("CustomerType");
				String orderMonth = rset.getString("OrderMonth");
				double totalOrderPrice = rset.getDouble("TotalOrderPrice");
				double totalOrderCost = rset.getDouble("TotalOrderCost");
				double profit = rset.getDouble("Profit");
				System.out.printf("%-20s%-20s%-20.2f%-20.2f%-20.2f\n",customerType,orderMonth,totalOrderPrice,totalOrderCost,profit);
				summedOrderPrice += totalOrderPrice;
				summedOrderCost += totalOrderCost;
				summedProfit += profit;
			}
			System.out.printf("%-20s%-20s%-20.2f%-20.2f%-20.2f\n","","Grand Total",summedOrderPrice,summedOrderCost,summedProfit);

		} catch (SQLException e) {
			e.printStackTrace();
		}

		conn.close();
	}

	public static Integer getTableNum(Integer orderId) throws SQLException, IOException {
		int tableNum = 0;
		String sql = "SELECT dinein_TableNum FROM dinein " +
		"WHERE ordertable_OrderID = ?";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			os.setInt(1, orderId);
			rset = os.executeQuery();
			while (rset.next()) {
				tableNum = rset.getInt("dinein_TableNum");
			}
			
			return tableNum;
		} catch (SQLException e) {
			e.printStackTrace();
		}

		return null;
	}
	

	public static boolean getPickupStatus(Integer orderId) throws SQLException, IOException {
		boolean tableNum = false;
		String sql = "SELECT pickup_IsPickedUp FROM pickup " +
		"WHERE ordertable_OrderID = ?";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			os.setInt(1, orderId);
			rset = os.executeQuery();
			while (rset.next()) {
				tableNum = rset.getBoolean("pickup_IsPickedUp");
			}
			
			return tableNum;
		} catch (SQLException e) {
			e.printStackTrace();
		}

		return false;
	}

	public static String getDeliveryAddress(Integer orderId) throws SQLException, IOException {
		String sql = "SELECT delivery_HouseNum, delivery_Street, delivery_City, " +
		"delivery_State, delivery_Zip " +
		"FROM delivery " +
		"WHERE ordertable_OrderID = ?";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			os.setInt(1, orderId);
			rset = os.executeQuery();
			int houseNum;
			String street = "";
			String city = "";
			String state = "";
			int zip;
			if (rset.next()) {
				houseNum = rset.getInt("delivery_HouseNum");
				street = rset.getString("delivery_Street");
				city = rset.getString("delivery_City");
				state = rset.getString("delivery_State");
				zip = rset.getInt("delivery_Zip");

				return houseNum + "\t" + street + "\t" + city + "\t" + state + "\t" + zip;
			} else {
				return null;
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}

		return null;
	}

	public static boolean getIsDelivered(Integer orderId) throws SQLException, IOException {
		String sql = "SELECT delivery_IsDelivered " +
		"FROM delivery " +
		"WHERE ordertable_OrderID = ?";

		try {
			PreparedStatement os;
			ResultSet rset;
			os = conn.prepareStatement(sql);
			os.setInt(1, orderId);
			rset = os.executeQuery();
			if (rset.next()) {
				return rset.getBoolean("delivery_IsDelivered");
			} else {
				return false;
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}

		return false;
	}

	
	/*
	 * These private methods help get the individual components of an SQL datetime object. 
	 * You're welcome to keep them or remove them....but they are usefull!
	 */
	private static int getYear(String date)// assumes date format 'YYYY-MM-DD HH:mm:ss'
	{
		return Integer.parseInt(date.substring(0,4));
	}
	private static int getMonth(String date)// assumes date format 'YYYY-MM-DD HH:mm:ss'
	{
		return Integer.parseInt(date.substring(5, 7));
	}
	private static int getDay(String date)// assumes date format 'YYYY-MM-DD HH:mm:ss'
	{
		return Integer.parseInt(date.substring(8, 10));
	}

	public static boolean checkDate(int year, int month, int day, String dateOfOrder)
	{
		if(getYear(dateOfOrder) > year)
			return true;
		else if(getYear(dateOfOrder) < year)
			return false;
		else
		{
			if(getMonth(dateOfOrder) > month)
				return true;
			else if(getMonth(dateOfOrder) < month)
				return false;
			else
			{
				if(getDay(dateOfOrder) >= day)
					return true;
				else
					return false;
			}
		}
	}


}